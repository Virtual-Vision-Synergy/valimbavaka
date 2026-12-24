package org.vvs.valimbavaka.feature.day.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import org.vvs.valimbavaka.feature.stock.controller.StockApiTestSupport;
import org.vvs.valimbavaka.feature.user.domain.RoleName;

/** SYS-17 : saisies rejouées un autre jour, vues à travers une dépense (la plus simple des écritures du jour). */
class LateEntryIT extends StockApiTestSupport {

    private static final String EXPENSES = "/api/v1/expenses";
    private static final Instant TWO_DAYS_AGO = Instant.now().minus(Duration.ofDays(2));

    private String admin;
    private String seller;

    @BeforeEach
    void openToday() throws Exception {
        removeTheExpenses(); // left by another test class of the same database
        admin = bearer(adminToken());
        seller = bearer(tokenOf(RoleName.SELLER));
        var status = mockMvc.perform(json(post("/api/v1/days"), admin, "{\"lines\":[]}"))
                .andReturn()
                .getResponse()
                .getStatus();
        assertThat(status).isIn(201, 409);
    }

    @AfterEach
    void removeTheExpenses() {
        jdbcTemplate.update("delete from expenses");
    }

    @Test
    void replay_entryOfAnotherDay_returns409LateEntryAndRecordsNothing() throws Exception {
        replay(UUID.randomUUID(), TWO_DAYS_AGO, false)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("LATE_ENTRY"));

        assertThat(count("select count(*) from expenses")).isZero();
    }

    @Test
    void replay_sameKeyOnceAccepted_recordsItTodayAndTracesIt() throws Exception {
        // Arrange
        var key = UUID.randomUUID();
        replay(key, TWO_DAYS_AGO, false).andExpect(status().isConflict());

        // Act
        replay(key, TWO_DAYS_AGO, true).andExpect(status().isCreated());

        // Assert
        assertThat(count("select count(*) from expenses")).isEqualTo(1);
        assertThat(count("select count(*) from journal_entries where resource_type = 'SYNC_ENTRY' "
                        + "and resource_id = '%s'".formatted(key)))
                .isEqualTo(1);
    }

    @Test
    void replay_entryOfToday_isRecordedWithoutQuestion() throws Exception {
        replay(UUID.randomUUID(), Instant.now(), false).andExpect(status().isCreated());
    }

    @Test
    void replay_dayStepOfAnotherDay_isRefusedUnlessItNamesItsDay() throws Exception {
        var cash = put("/api/v1/days/closing/cash").header("X-Entered-At", TWO_DAYS_AGO.toString());
        mockMvc.perform(json(cash.header("X-Late-Entry", "accepted"), admin, "{}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("LATE_ENTRY"));

        var lock = post("/api/v1/days/closing/lock?date=2020-01-01").header("X-Entered-At", TWO_DAYS_AGO.toString());
        mockMvc.perform(json(lock, admin, ""))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("CONFLICT"));
    }

    private ResultActions replay(UUID key, Instant enteredAt, boolean accepted) throws Exception {
        var request =
                post(EXPENSES).header("Idempotency-Key", key.toString()).header("X-Entered-At", enteredAt.toString());
        if (accepted) {
            request.header("X-Late-Entry", "accepted");
        }
        var store = jdbcTemplate.queryForObject("select id from stock_locations where code = 'STORE'", UUID.class);
        return mockMvc.perform(json(request, seller, """
                {"amount":5000,"category":"MEAL","paymentMethod":"CASH","stockLocationId":"%s","reason":"taxi"}
                """.formatted(store)));
    }

    private static MockHttpServletRequestBuilder json(
            MockHttpServletRequestBuilder request, String token, String body) {
        return request.header(HttpHeaders.AUTHORIZATION, token)
                .contentType(MediaType.APPLICATION_JSON)
                .content(body);
    }

    private Integer count(String sql) {
        return jdbcTemplate.queryForObject(sql, Integer.class);
    }
}
