package org.vvs.valimbavaka.feature.dayclosing.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDate;
import java.util.UUID;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;

import org.vvs.valimbavaka.feature.stock.controller.StockApiTestSupport;
import org.vvs.valimbavaka.feature.user.domain.RoleName;

/** Gaps to review (JR-09): written in the tables, since a real lock depends on what the other classes left. */
class ClosingGapIT extends StockApiTestSupport {

    private static final String GAPS = "/api/v1/days/closing/gaps";
    /** A date no other class uses. */
    private static final LocalDate DAY = LocalDate.of(2001, 5, 6);

    private UUID dayId;
    private UUID soap;
    private UUID gapId;

    @BeforeEach
    void closeADayWithAMissingSoapAndASurplusOfCash() throws Exception {
        soap = createArticle(uniqueName());
        dayId = UUID.randomUUID();
        jdbcTemplate.update(
                "insert into business_days (id, business_date, status, created_at, updated_at) "
                        + "values (?, ?, 'CLOSED', now(), now())",
                dayId,
                DAY);
        gapId = insertGap(soap, 10, 9, -8500);
        insertGap(null, 100000, 108500, 8500);
    }

    @AfterEach
    void removeTheDay() {
        jdbcTemplate.update("delete from closing_gaps where business_day_id = ?", dayId);
        jdbcTemplate.update("delete from business_days where id = ?", dayId);
    }

    @Test
    void getGaps_withoutTokenOrPermission_isRefused() throws Exception {
        mockMvc.perform(get(GAPS)).andExpect(status().isUnauthorized());
        mockMvc.perform(get(GAPS).header(HttpHeaders.AUTHORIZATION, bearer(tokenOf(RoleName.SELLER))))
                .andExpect(status().isForbidden());
        review(RoleName.SELLER, gapId, "{\"reason\":\"LOSS\"}").andExpect(status().isForbidden());
    }

    @Test
    void getGaps_cashSurplusEqualToTheMissingArticle_suggestsAForgottenSale() throws Exception {
        list().andExpect(status().isOk())
                .andExpect(jsonPath("$.totalCount").value(2))
                .andExpect(jsonPath("$.items[?(@.id == '%s')].gap".formatted(gapId))
                        .value(-1.0))
                .andExpect(jsonPath("$.items[?(@.id == '%s')].hints[0].type".formatted(gapId))
                        .value("FORGOTTEN_SALE"));
    }

    @Test
    void getGaps_periodReversed_returns422() throws Exception {
        mockMvc.perform(get(GAPS)
                        .param("from", "2026-12-24")
                        .param("to", "2026-12-23")
                        .header(HttpHeaders.AUTHORIZATION, bearer(adminToken())))
                .andExpect(status().isUnprocessableContent());
    }

    @Test
    void review_reasonAndNote_leavesTheListToReviewAndIsTraced() throws Exception {
        // Act
        review(RoleName.ADMIN, gapId, "{\"reason\":\"OTHER\",\"note\":\" vente oubliée \"}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("REVIEWED"))
                .andExpect(jsonPath("$.finalReason").value("OTHER"))
                .andExpect(jsonPath("$.reviewNote").value("vente oubliée"))
                .andExpect(jsonPath("$.reviewedBy").isNotEmpty());

        // Assert
        list().andExpect(jsonPath("$.totalCount").value(1));
        var trace = jdbcTemplate.queryForObject(
                "select description from journal_entries where resource_type = 'CLOSING_GAP' and resource_id = ?",
                String.class,
                gapId);
        assertThat(trace).startsWith("Écart du 06/05/2001 vérifié, Boutique,").endsWith("-1 : Autre, vente oubliée");
    }

    @Test
    void review_articleWithoutReasonOrUnknownGap_isRefused() throws Exception {
        review(RoleName.ADMIN, gapId, "{\"note\":\"?\"}")
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.detail").value(containsString("Choisissez le motif")));
        review(RoleName.ADMIN, UUID.randomUUID(), "{\"reason\":\"LOSS\"}").andExpect(status().isNotFound());
    }

    private ResultActions list() throws Exception {
        return mockMvc.perform(get(GAPS)
                .param("from", DAY.toString())
                .param("to", DAY.toString())
                .param("status", "TO_REVIEW")
                .header(HttpHeaders.AUTHORIZATION, bearer(adminToken())));
    }

    private ResultActions review(RoleName role, UUID id, String body) throws Exception {
        var token = role == RoleName.ADMIN ? adminToken() : tokenOf(role);
        return mockMvc.perform(put(GAPS + "/" + id + "/review")
                .header(HttpHeaders.AUTHORIZATION, bearer(token))
                .contentType(MediaType.APPLICATION_JSON)
                .content(body));
    }

    private UUID insertGap(UUID articleId, int expected, int counted, int value) {
        var id = UUID.randomUUID();
        jdbcTemplate.update(
                "insert into closing_gaps (id, business_day_id, business_date, location_id, article_id, expected, "
                        + "counted, value_amount, status, created_at, updated_at) "
                        + "values (?, ?, ?, ?, ?, ?, ?, ?, 'TO_REVIEW', now(), now())",
                id,
                dayId,
                DAY,
                location("STORE"),
                articleId,
                expected,
                counted,
                value);
        return id;
    }
}
