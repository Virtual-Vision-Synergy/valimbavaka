package org.vvs.valimbavaka.feature.withdrawal.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;

import com.jayway.jsonpath.JsonPath;

import org.vvs.valimbavaka.feature.stock.controller.StockApiTestSupport;
import org.vvs.valimbavaka.feature.user.domain.RoleName;

/** DEP-02: cash handed over and its effect on the closing cash. Each test removes its withdrawals. */
class WithdrawalIT extends StockApiTestSupport {

    private static final String WITHDRAWALS = "/api/v1/withdrawals";
    private static final String CASH = "/api/v1/days/closing/cash";
    private static final LocalDate TODAY = LocalDate.now(ZoneId.of("Indian/Antananarivo"));
    private static final String PERIOD = "?from=%s&to=%s".formatted(TODAY, TODAY);

    private String admin;

    @BeforeEach
    void openToday() throws Exception {
        admin = bearer(adminToken());
        var status = send("/api/v1/days", admin, "{\"lines\":[]}")
                .andReturn()
                .getResponse()
                .getStatus();
        assertThat(status).isIn(201, 409);
    }

    @AfterEach
    void reopenTodayAndRemoveTheWithdrawals() {
        jdbcTemplate.update("update business_days set status = 'OPEN' where status = 'CLOSED'");
        jdbcTemplate.update("delete from withdrawals");
    }

    @Test
    void withdrawals_withoutToken_return401() throws Exception {
        for (var url :
                List.of(WITHDRAWALS + PERIOD, WITHDRAWALS + "/summary" + PERIOD, WITHDRAWALS + "/export" + PERIOD)) {
            mockMvc.perform(get(url))
                    .andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));
        }
        mockMvc.perform(post(WITHDRAWALS)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body("1", "STORE")))
                .andExpect(status().isUnauthorized());
    }

    @ParameterizedTest
    @EnumSource(value = RoleName.class, names = "ADMIN", mode = EnumSource.Mode.EXCLUDE)
    void withdrawals_notAdministrator_return403(RoleName role) throws Exception {
        var token = bearer(tokenOf(role));
        for (var url :
                List.of(WITHDRAWALS + PERIOD, WITHDRAWALS + "/summary" + PERIOD, WITHDRAWALS + "/export" + PERIOD)) {
            mockMvc.perform(get(url).header(HttpHeaders.AUTHORIZATION, token)).andExpect(status().isForbidden());
        }
        var cancellation = WITHDRAWALS + "/" + create("15000", "STORE") + "/cancellation";
        send(cancellation, token, "{\"reason\":\"doublon\"}").andExpect(status().isForbidden());
        send(cancellation.replace("cancellation", "confirmation"), token, "{\"received\":1,\"beneficiary\":\"x\"}")
                .andExpect(status().isForbidden());
        send(WITHDRAWALS, token, body("1", "STORE"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));
    }

    @Test
    void recordWithdrawal_administrator_ignoresTheServerFieldsAndTracesIt() throws Exception {
        // Arrange
        var request = body("15000", "STORE")
                .replaceFirst(
                        "\\{",
                        "{\"id\":\"%s\",\"number\":\"X\",\"status\":\"CANCELLED\",\"businessDate\":\"2020-01-01\","
                                .formatted(UUID.randomUUID()));

        // Act
        var id = JsonPath.<String>read(
                send(WITHDRAWALS, admin, request)
                        .andExpect(status().isCreated())
                        .andExpect(jsonPath("$.number").value(org.hamcrest.Matchers.startsWith("DEC-")))
                        .andExpect(jsonPath("$.status").value("VALIDATED"))
                        .andExpect(jsonPath("$.businessDate").value(TODAY.toString()))
                        .andExpect(jsonPath("$.beneficiary").value("Le chef"))
                        .andExpect(jsonPath("$.reason").isEmpty())
                        .andExpect(jsonPath("$.recordedByName").value("Rasoa Rakoto"))
                        .andReturn()
                        .getResponse()
                        .getContentAsString(),
                "$.id");

        // Assert
        var traces = jdbcTemplate.queryForObject(
                "select count(*) from journal_entries where resource_type = 'WITHDRAWAL' and action = 'CREATE' "
                        + "and resource_id = ?::uuid",
                Integer.class,
                id);
        assertThat(traces).isEqualTo(1);
    }

    @Test
    void recordWithdrawal_invalidData_returns422() throws Exception {
        var invalid = List.of(
                body("0", "STORE"),
                body("-1", "STORE"),
                body("10.005", "STORE"),
                body("10000000000000", "STORE"),
                body("null", "STORE"),
                body("1", "WAREHOUSE"),
                body("1", "STORE").replace(" Le chef ", "   "),
                body("1", "STORE").replace(" Le chef ", "x".repeat(101)));
        for (var request : invalid) {
            send(WITHDRAWALS, admin, request)
                    .andExpect(status().isUnprocessableContent())
                    .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));
        }
    }

    @Test
    void recordWithdrawal_dayClosed_returns409() throws Exception {
        // Arrange
        jdbcTemplate.update("update business_days set status = 'CLOSED' where business_date = ?", TODAY);

        // Act + Assert
        send(WITHDRAWALS, admin, body("1", "STORE"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("CONFLICT"));
    }

    @Test
    void closingCash_withdrawal_isTakenOffItsOwnTillAndNeitherTheExpensesNorTheNet() throws Exception {
        // Arrange
        var before = read(CASH);
        var delivery = cash("DELIVERY", "expected");
        var store = cash("STORE", "expected");

        // Act
        create("300000", "STORE");

        // Assert
        assertThat(store.subtract(cash("STORE", "expected"))).isEqualByComparingTo("300000");
        assertThat(cash("STORE", "withdrawals")).isEqualByComparingTo("300000");
        assertThat(cash("DELIVERY", "expected")).isEqualByComparingTo(delivery);
        var after = read(CASH);
        for (var total : List.of("$.expensesTotal", "$.netTotal")) {
            assertThat(JsonPath.<Object>read(after, total)).isEqualTo(JsonPath.<Object>read(before, total));
        }
    }

    @Test
    void recordWithdrawal_sentAgainOnceTheKeyIsPurged_returnsTheFirstOne() throws Exception {
        // Arrange : la réponse mémorisée a disparu, la saisie a gardé la clé
        var key = UUID.randomUUID();
        var request = body("15000", "STORE");
        var first = createOnce(request, key);
        jdbcTemplate.update("delete from idempotency_keys where idempotency_key = ?", key);

        // Act + Assert
        assertThat(createOnce(request, key)).isEqualTo(first);
        assertThat(jdbcTemplate.queryForObject(
                        "select count(*) from withdrawals where request_key = ?", Integer.class, key))
                .isEqualTo(1);
    }

    @Test
    void cancelWithdrawal_administrator_givesTheCashBackOnce() throws Exception {
        // Arrange
        var before = cash("STORE", "expected");
        var url = WITHDRAWALS + "/" + create("15000", "STORE") + "/cancellation";

        // Act + Assert
        send(url, admin, "{\"reason\":\" \"}").andExpect(status().isUnprocessableContent());
        send(url, admin, "{\"reason\":\"doublon\"}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELLED"))
                .andExpect(jsonPath("$.cancelReason").value("doublon"));
        send(url, admin, "{\"reason\":\"doublon\"}").andExpect(status().isConflict());
        assertThat(cash("STORE", "expected")).isEqualByComparingTo(before);
    }

    @Test
    void cancelWithdrawal_dayClosed_returns409() throws Exception {
        // Arrange
        var url = WITHDRAWALS + "/" + create("15000", "STORE") + "/cancellation";
        jdbcTemplate.update("update business_days set status = 'CLOSED' where business_date = ?", TODAY);

        // Act + Assert
        send(url, admin, "{\"reason\":\"doublon\"}").andExpect(status().isConflict());
    }

    @Test
    void cancelWithdrawal_unknown_returns404() throws Exception {
        send(WITHDRAWALS + "/" + UUID.randomUUID() + "/cancellation", admin, "{\"reason\":\"x\"}")
                .andExpect(status().isNotFound());
    }

    @Test
    void getWithdrawals_filtersAndSummary_leaveTheCancelledOnesOutOfTheTotals() throws Exception {
        // Arrange
        create("15000", "STORE");
        create("7000", "STORE");
        var cancelled = create("999", "STORE");
        send(WITHDRAWALS + "/" + cancelled + "/cancellation", admin, "{\"reason\":\"x\"}")
                .andExpect(status().isOk());

        // Act + Assert
        list(PERIOD).andExpect(jsonPath("$.totalCount").value(3));
        list(PERIOD + "&status=VALIDATED").andExpect(jsonPath("$.totalCount").value(2));
        list(PERIOD + "&search=CHEF").andExpect(jsonPath("$.totalCount").value(3));
        list("/summary" + PERIOD)
                .andExpect(jsonPath("$.count").value(2))
                .andExpect(jsonPath("$.total").value(22000.0));
    }

    @Test
    void getWithdrawals_invalidPeriodOrSize_isRefused() throws Exception {
        for (var query :
                List.of("?from=2026-12-22&to=2026-12-21", "?from=2026-01-01&to=2027-01-02", PERIOD + "&size=101")) {
            get422(query);
        }
        mockMvc.perform(get(WITHDRAWALS).header(HttpHeaders.AUTHORIZATION, admin))
                .andExpect(status().isBadRequest());
    }

    @Test
    void exportWithdrawals_administrator_downloadsThePdf() throws Exception {
        create("15000", "STORE");

        mockMvc.perform(get(WITHDRAWALS + "/export/pdf" + PERIOD).header(HttpHeaders.AUTHORIZATION, admin))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PDF));
    }

    private void get422(String query) throws Exception {
        mockMvc.perform(get(WITHDRAWALS + query).header(HttpHeaders.AUTHORIZATION, admin))
                .andExpect(status().isUnprocessableContent());
    }

    private ResultActions list(String suffix) throws Exception {
        return mockMvc.perform(get(WITHDRAWALS + suffix).header(HttpHeaders.AUTHORIZATION, admin))
                .andExpect(status().isOk());
    }

    private ResultActions send(String url, String token, String json) throws Exception {
        return mockMvc.perform(post(url)
                .header(HttpHeaders.AUTHORIZATION, token)
                .contentType(MediaType.APPLICATION_JSON)
                .content(json));
    }

    private String createOnce(String json, UUID key) throws Exception {
        var created = mockMvc.perform(post(WITHDRAWALS)
                        .header(HttpHeaders.AUTHORIZATION, admin)
                        .header("Idempotency-Key", key)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json))
                .andExpect(status().isCreated())
                .andReturn();
        return JsonPath.read(created.getResponse().getContentAsString(), "$.id");
    }

    private String create(String amount, String location) throws Exception {
        var json = send(WITHDRAWALS, admin, body(amount, location))
                .andExpect(status().isCreated())
                .andReturn()
                .getResponse()
                .getContentAsString();
        return JsonPath.read(json, "$.id");
    }

    private String body(String amount, String location) {
        return """
                {"amount":%s,"stockLocationId":"%s","beneficiary":" Le chef "}
                """.formatted(amount, location(location)).strip();
    }

    private String read(String url) throws Exception {
        return mockMvc.perform(get(url).header(HttpHeaders.AUTHORIZATION, admin))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();
    }

    private BigDecimal cash(String code, String field) throws Exception {
        List<Object> values = JsonPath.read(read(CASH), "$.locations[?(@.code=='%s')].%s".formatted(code, field));
        return new BigDecimal(values.getFirst().toString());
    }
}
