package org.vvs.valimbavaka.feature.dayclosing.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.support.TransactionTemplate;

import com.jayway.jsonpath.JsonPath;

import org.vvs.valimbavaka.feature.day.service.BusinessDayService;
import org.vvs.valimbavaka.feature.stock.controller.StockApiTestSupport;
import org.vvs.valimbavaka.feature.user.domain.RoleName;

/** JR-06: a day nobody closed the evening before is closed with its date, and a sale never crosses the closing. */
class DayClosingForgottenDayIT extends StockApiTestSupport {

    private static final String CLOSING = "/api/v1/days/closing";
    private static final LocalDate TODAY = LocalDate.now(ZoneId.of("Indian/Antananarivo"));
    private static final LocalDate YESTERDAY = TODAY.minusDays(1);

    @Autowired
    private BusinessDayService businessDayService;

    @Autowired
    private TransactionTemplate transactionTemplate;

    @BeforeEach
    void openToday() throws Exception {
        closeTheOlderDays();
        var status = perform(post("/api/v1/days")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"lines\":[]}"))
                .andReturn()
                .getResponse()
                .getStatus();
        assertThat(status).isIn(201, 409);
    }

    @AfterEach
    void bringTheDayBackToToday() {
        jdbcTemplate.update("update business_days set business_date = ? where business_date = ?", TODAY, YESTERDAY);
        jdbcTemplate.update("update business_days set status = 'OPEN' where business_date = ?", TODAY);
        jdbcTemplate.update("delete from closing_gaps");
        jdbcTemplate.update("delete from day_closing_counts");
        jdbcTemplate.update("delete from day_closing_cash");
    }

    @Test
    void lock_sellerOnTheForgottenDay_closesItAndTheChecklistStopsNamingIt() throws Exception {
        // Arrange: today's day becomes the one of the evening before, still open, the only one of the shared database
        jdbcTemplate.update("update business_days set status = 'CLOSED' where business_date < ?", YESTERDAY);
        leaveTheDayOpenSinceYesterday();
        perform(get(CLOSING)).andExpect(status().isConflict());
        perform(get(CLOSING + "/checklist"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.forgottenDate").value(YESTERDAY.toString()));
        countEverythingYesterday();

        // Act: a seller may close the day as well as the administrator
        mockMvc.perform(post(CLOSING + "/lock")
                        .param("date", YESTERDAY.toString())
                        .header(HttpHeaders.AUTHORIZATION, bearer(tokenOf(RoleName.SELLER))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.businessDate").value(YESTERDAY.toString()))
                .andExpect(jsonPath("$.status").value("CLOSED"));

        // Assert
        perform(get(CLOSING + "/checklist"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.forgottenDate").doesNotExist());
        perform(post(CLOSING + "/lock").param("date", YESTERDAY.toString())).andExpect(status().isConflict());
    }

    @Test
    void closing_dateNeverOpened_returns409NamingThatDate() throws Exception {
        perform(get(CLOSING).param("date", "2020-01-02"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("La journée du 02/01/2020 n'est pas ouverte."));
    }

    @Test
    void closing_dateThatIsNotADate_returns400() throws Exception {
        perform(get(CLOSING).param("date", "hier")).andExpect(status().isBadRequest());
    }

    @Test
    void lock_saleBeingRecorded_waitsForItsEnd() throws Exception {
        // Arrange
        var pool = Executors.newSingleThreadExecutor();
        Callable<Integer> lock =
                () -> perform(post(CLOSING + "/lock")).andReturn().getResponse().getStatus();

        // Act: requireOpenDay is the first thing a sale does, in the transaction that records it
        var closing = transactionTemplate.execute(transaction -> {
            businessDayService.requireOpenDay();
            var submitted = pool.submit(lock);
            assertThatThrownBy(() -> submitted.get(2, TimeUnit.SECONDS)).isInstanceOf(TimeoutException.class);
            return submitted;
        });

        // Assert: once the sale is over the closing goes on (422 when a line is not counted)
        assertThat(closing.get(30, TimeUnit.SECONDS)).isIn(200, 422);
        pool.shutdown();
    }

    private void leaveTheDayOpenSinceYesterday() {
        jdbcTemplate.update("update business_days set business_date = ? where business_date = ?", YESTERDAY, TODAY);
    }

    /** Counts each line on its theoretical quantity, or 0 with a reason when it is negative, then the cash. */
    private void countEverythingYesterday() throws Exception {
        var json = perform(get(CLOSING).param("date", YESTERDAY.toString()))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();
        var counts = new ArrayList<String>();
        List<Map<String, Object>> locations = JsonPath.read(json, "$.locations");
        for (var location : locations) {
            for (var line : JsonPath.<List<Map<String, Object>>>read(location, "$.lines")) {
                counts.add(countOf(location.get("locationId"), line));
            }
        }
        if (!counts.isEmpty()) {
            save("/counts", counts);
        }
        var cash = new ArrayList<String>();
        for (var code : List.of("STORE", "DELIVERY", "TRADE_SHOW")) {
            cash.add("{\"locationId\":\"%s\",\"counted\":0,\"note\":\"essai\"}".formatted(location(code)));
        }
        save("/cash", cash);
    }

    private static String countOf(Object locationId, Map<String, Object> line) {
        var theoretical = new BigDecimal(String.valueOf(line.get("theoretical")));
        return "{\"locationId\":\"%s\",\"articleId\":\"%s\",\"counted\":%s,\"reason\":%s}"
                .formatted(
                        locationId,
                        line.get("articleId"),
                        theoretical.max(BigDecimal.ZERO).toPlainString(),
                        theoretical.signum() < 0 ? "\"OTHER\"" : "null");
    }

    private void save(String path, List<String> counts) throws Exception {
        perform(put(CLOSING + path)
                        .param("date", YESTERDAY.toString())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"counts\":[%s]}".formatted(String.join(",", counts))))
                .andExpect(status().isOk());
    }

    private ResultActions perform(MockHttpServletRequestBuilder request) throws Exception {
        return mockMvc.perform(request.header(HttpHeaders.AUTHORIZATION, bearer(adminToken())));
    }
}
