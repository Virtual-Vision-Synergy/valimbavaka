package org.vvs.valimbavaka.feature.day.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.util.UUID;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;

import com.jayway.jsonpath.JsonPath;

import org.vvs.valimbavaka.feature.stock.controller.StockApiTestSupport;
import org.vvs.valimbavaka.feature.stock.domain.StockMovementType;

/** JR-10: once the day is locked, no chosen movement touches the counted stock of a point of sale. */
class LockedDayStockIT extends StockApiTestSupport {

    private UUID soap;

    /** Ten units in the store and in the warehouse, then the day of today is closed. */
    @BeforeEach
    void stockThenCloseToday() throws Exception {
        send("/api/v1/days", "{\"lines\":[]}");
        soap = createArticle(uniqueName());
        move(soap, "WAREHOUSE", StockMovementType.RECEIPT, "10");
        move(soap, "STORE", StockMovementType.RECEIPT, "10");
        jdbcTemplate.update("update business_days set status = 'CLOSED', updated_at = now() "
                + "where business_date = (now() at time zone 'Indian/Antananarivo')::date");
    }

    @AfterEach
    void reopenToday() {
        jdbcTemplate.update("update business_days set status = 'OPEN' where status = 'CLOSED'");
    }

    @Test
    void createTransfer_toTheCountedStore_returns409SayingWhatToDoAndMovesNothing() throws Exception {
        send("/api/v1/transfers", transfer("WAREHOUSE", "STORE"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("CONFLICT"))
                .andExpect(jsonPath("$.detail").value(containsString("enregistrez ce transfert demain")));
        assertThat(balance("STORE")).isEqualByComparingTo("10");
    }

    @Test
    void recordReturn_fromTheCountedStore_returns409AndMovesNothing() throws Exception {
        send("/api/v1/transfers/returns", transfer("STORE", "WAREHOUSE"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value(containsString("enregistrez ce retour demain")));
        assertThat(balance("STORE")).isEqualByComparingTo("10");
    }

    @Test
    void getClosing_movementAfterTheLock_isNotShownOnTheSignedClosing() throws Exception {
        // Arrange: goods that come back after the lock (failed delivery, shooting return)
        var before = closingLine();

        // Act
        move(soap, "STORE", StockMovementType.RETURN, "3");

        // Assert
        assertThat(balance("STORE")).isEqualByComparingTo("13");
        assertThat(closingLine()).isEqualTo(before);
    }

    private String closingLine() throws Exception {
        var json = mockMvc.perform(get("/api/v1/days/closing").header(HttpHeaders.AUTHORIZATION, bearer(adminToken())))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();
        return JsonPath.read(json, "$.locations[*].lines[?(@.articleId == '%s')]".formatted(soap))
                .toString();
    }

    private ResultActions send(String url, String body) throws Exception {
        return mockMvc.perform(post(url)
                .header(HttpHeaders.AUTHORIZATION, bearer(adminToken()))
                .contentType(MediaType.APPLICATION_JSON)
                .content(body));
    }

    private String transfer(String from, String to) {
        return "{\"fromLocationId\":\"%s\",\"toLocationId\":\"%s\",\"lines\":[{\"articleId\":\"%s\",\"quantity\":2}]}"
                .formatted(location(from), location(to), soap);
    }

    private BigDecimal balance(String code) {
        return jdbcTemplate.queryForObject(
                "select sum(quantity) from stock_movements where article_id = ? and location_id = ?",
                BigDecimal.class,
                soap,
                location(code));
    }
}
