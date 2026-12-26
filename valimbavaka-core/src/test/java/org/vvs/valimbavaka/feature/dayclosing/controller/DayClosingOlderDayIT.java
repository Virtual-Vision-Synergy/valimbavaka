package org.vvs.valimbavaka.feature.dayclosing.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.UUID;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;

import org.vvs.valimbavaka.feature.stock.controller.StockApiTestSupport;
import org.vvs.valimbavaka.feature.user.domain.RoleName;

/** JR-15: a day left open is closed before the days after it, otherwise its cash is counted nowhere. */
class DayClosingOlderDayIT extends StockApiTestSupport {

    private static final String CLOSING = "/api/v1/days/closing";
    private static final LocalDate TODAY = LocalDate.now(ZoneId.of("Indian/Antananarivo"));
    private static final LocalDate YESTERDAY = TODAY.minusDays(1);
    private static final LocalDate DAY_BEFORE = TODAY.minusDays(2);

    /** Only the days added by the test are removed: those of the other tests may hold sales. */
    private final UUID yesterdayId = UUID.randomUUID();

    private final UUID dayBeforeId = UUID.randomUUID();

    private String seller;

    @BeforeEach
    void openToday() throws Exception {
        closeTheOlderDays();
        seller = bearer(tokenOf(RoleName.SELLER));
        var status =
                send("/api/v1/days", "{\"lines\":[]}").andReturn().getResponse().getStatus();
        assertThat(status).isIn(201, 409);
    }

    @AfterEach
    void removeTheDays() {
        jdbcTemplate.update("delete from business_days where id in (?, ?)", yesterdayId, dayBeforeId);
        closeTheOlderDays();
    }

    @Test
    void lockAndPrepare_yesterdayLeftOpen_return409NamingIt() throws Exception {
        // Arrange
        addDay(yesterdayId, YESTERDAY, "OPEN");
        var expected = "Clôturez d'abord la journée du %s : elle est restée ouverte."
                .formatted(DateTimeFormatter.ofPattern("dd/MM/yyyy").format(YESTERDAY));
        var preparation = "{\"count\":{\"locationId\":\"%s\",\"counted\":9000,\"note\":null},\"amount\":7000}"
                .formatted(location("STORE"));

        // Act + Assert
        for (var request : new String[][] {{"/lock", ""}, {"/cash/preparations", preparation}}) {
            send(CLOSING + request[0], request[1])
                    .andExpect(status().isConflict())
                    .andExpect(jsonPath("$.code").value("CONFLICT"))
                    .andExpect(jsonPath("$.detail").value(expected));
        }
        assertThat(jdbcTemplate.queryForObject("select count(*) from day_closing_cash", Long.class))
                .isZero();
    }

    @Test
    void checklistAndOpening_yesterdayLeftOpen_nameTheDayToCloseFirst() throws Exception {
        // Arrange
        addDay(yesterdayId, YESTERDAY, "OPEN");

        // Act + Assert
        read(CLOSING + "/checklist").andExpect(jsonPath("$.blockingDate").value(YESTERDAY.toString()));
        read(CLOSING + "/checklist?date=" + YESTERDAY)
                .andExpect(jsonPath("$.blockingDate").doesNotExist());
        read("/api/v1/days/opening").andExpect(jsonPath("$.unclosedDay").value(YESTERDAY.toString()));
    }

    @Test
    void checklist_laterDayAlreadyClosed_blocksNothing() throws Exception {
        // Arrange: the closing of yesterday already counted the cash of the day before
        addDay(dayBeforeId, DAY_BEFORE, "OPEN");
        addDay(yesterdayId, YESTERDAY, "CLOSED");

        // Act + Assert
        read(CLOSING + "/checklist")
                .andExpect(jsonPath("$.forgottenDate").value(DAY_BEFORE.toString()))
                .andExpect(jsonPath("$.blockingDate").doesNotExist());
    }

    private void addDay(UUID id, LocalDate date, String status) {
        jdbcTemplate.update("""
                insert into business_days (id, business_date, status, created_at, updated_at, version)
                values (?, ?, ?, now(), now(), 0)
                on conflict (business_date) do update set status = excluded.status
                """, id, date, status);
    }

    private ResultActions read(String url) throws Exception {
        return mockMvc.perform(get(url).header(HttpHeaders.AUTHORIZATION, seller))
                .andExpect(status().isOk());
    }

    private ResultActions send(String url, String json) throws Exception {
        return mockMvc.perform(post(url)
                .header(HttpHeaders.AUTHORIZATION, seller)
                .contentType(MediaType.APPLICATION_JSON)
                .content(json));
    }
}
