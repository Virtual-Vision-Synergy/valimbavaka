package org.vvs.valimbavaka.feature.dayclosing.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;

import com.jayway.jsonpath.JsonPath;

import org.vvs.valimbavaka.feature.stock.controller.StockApiTestSupport;
import org.vvs.valimbavaka.feature.user.domain.RoleName;

/** DEP-05: the amount received of a prepared withdrawal was typed wrong. Each test removes its rows. */
class WithdrawalCorrectionIT extends StockApiTestSupport {

    private static final String CASH = "/api/v1/days/closing/cash";
    private static final String WITHDRAWALS = "/api/v1/withdrawals/";
    private static final LocalDate TODAY = LocalDate.now(ZoneId.of("Indian/Antananarivo"));

    private String admin;
    private String seller;
    private String id;

    @BeforeEach
    void prepareAndConfirm() throws Exception {
        closeTheOlderDays();
        admin = bearer(adminToken());
        seller = bearer(tokenOf(RoleName.SELLER));
        send("/api/v1/days", admin, "{\"lines\":[]}");
        send(
                        CASH + "/preparations",
                        seller,
                        "{\"count\":{\"locationId\":\"%s\",\"counted\":9000,\"note\":\"essai\"},\"amount\":7000}"
                                .formatted(location("STORE")))
                .andExpect(status().isCreated());
        id = JsonPath.read(till().get("preparation"), "$.id");
        send(WITHDRAWALS + id + "/confirmation", admin, "{\"received\":700,\"beneficiary\":\"Le chef\"}")
                .andExpect(status().isOk());
    }

    @AfterEach
    void removeTheRows() {
        jdbcTemplate.update("delete from closing_gaps");
        jdbcTemplate.update("delete from withdrawals");
        jdbcTemplate.update("delete from day_closing_cash");
        jdbcTemplate.update("update business_days set status = 'OPEN' where business_date = ?", TODAY);
    }

    @Test
    void correct_withoutTokenOrNotAdministrator_isRefused() throws Exception {
        mockMvc.perform(post(correction())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body("7000", "zéro oublié")))
                .andExpect(status().isUnauthorized());
        send(correction(), seller, body("7000", "zéro oublié")).andExpect(status().isForbidden());
        send(correction(), bearer(tokenOf(RoleName.DELIVERY_DRIVER)), body("7000", "zéro oublié"))
                .andExpect(status().isForbidden());
    }

    @Test
    void correct_invalidBody_returns422AndChangesNothing() throws Exception {
        for (var content : List.of(
                body("-1", "zéro oublié"),
                body("null", "zéro oublié"),
                body("7000.001", "zéro oublié"),
                body("7000", "  "),
                body("7000", "x".repeat(201)),
                body("700", "même montant"))) {
            send(correction(), admin, content)
                    .andExpect(status().isUnprocessableContent())
                    .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));
        }
        assertThat(gapValue()).isEqualByComparingTo("-6300");
    }

    @Test
    void correct_dayClosed_movesTheGapAndNoTill() throws Exception {
        // Arrange
        var till = till();
        jdbcTemplate.update("update business_days set status = 'CLOSED' where business_date = ?", TODAY);

        // Act
        send(correction(), admin, body("6800", "zéro oublié"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.amount").value(7000))
                .andExpect(jsonPath("$.receivedAmount").value(6800));

        // Assert
        assertThat(gapValue()).isEqualByComparingTo("-200");
        jdbcTemplate.update("update business_days set status = 'OPEN' where business_date = ?", TODAY);
        for (var field : List.of("expected", "counted", "prepared", "floatLeft")) {
            assertThat(till().get(field)).as(field).isEqualTo(till.get(field));
        }
    }

    @Test
    void correct_wholeAmount_closesTheGapWithTheMotive() throws Exception {
        // Act
        send(correction(), admin, body("7000", "zéro oublié")).andExpect(status().isOk());

        // Assert
        gaps("TO_REVIEW").andExpect(jsonPath("$.items", hasSize(0)));
        gaps("REVIEWED")
                .andExpect(jsonPath("$.items", hasSize(1)))
                .andExpect(jsonPath("$.items[0].reviewNote").value("zéro oublié"));
    }

    @Test
    void correct_unknownOrCancelled_returns404Or409() throws Exception {
        send(WITHDRAWALS + UUID.randomUUID() + "/correction", admin, body("7000", "zéro oublié"))
                .andExpect(status().isNotFound());
        send(WITHDRAWALS + id + "/cancellation", admin, "{\"reason\":\"doublon\"}")
                .andExpect(status().isOk());

        send(correction(), admin, body("7000", "zéro oublié")).andExpect(status().isConflict());
    }

    private String correction() {
        return WITHDRAWALS + id + "/correction";
    }

    private static String body(String received, String reason) {
        return "{\"received\":%s,\"reason\":\"%s\"}".formatted(received, reason);
    }

    private BigDecimal gapValue() {
        return jdbcTemplate.queryForObject(
                "select value_amount from closing_gaps where withdrawal_id = ?", BigDecimal.class, UUID.fromString(id));
    }

    private ResultActions gaps(String status) throws Exception {
        return mockMvc.perform(
                get("/api/v1/days/closing/gaps?status=" + status).header(HttpHeaders.AUTHORIZATION, admin));
    }

    private ResultActions send(String url, String token, String json) throws Exception {
        return mockMvc.perform(post(url)
                .header(HttpHeaders.AUTHORIZATION, token)
                .contentType(MediaType.APPLICATION_JSON)
                .content(json));
    }

    private Map<String, Object> till() throws Exception {
        var json = mockMvc.perform(get(CASH).header(HttpHeaders.AUTHORIZATION, admin))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();
        List<Map<String, Object>> lines = JsonPath.read(json, "$.locations[?(@.code=='STORE')]");
        return lines.getFirst();
    }
}
