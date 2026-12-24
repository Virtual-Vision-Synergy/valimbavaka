package org.vvs.valimbavaka.feature.expense.controller;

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
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;

import com.jayway.jsonpath.JsonPath;

import org.vvs.valimbavaka.feature.stock.controller.StockApiTestSupport;
import org.vvs.valimbavaka.feature.user.domain.RoleName;

/** DEP-01: internal expenses and their effect on the closing cash. Each test removes its expenses. */
class ExpenseIT extends StockApiTestSupport {

    private static final String EXPENSES = "/api/v1/expenses";
    private static final LocalDate TODAY = LocalDate.now(ZoneId.of("Indian/Antananarivo"));
    private static final String PERIOD = "?from=%s&to=%s".formatted(TODAY, TODAY);

    private String admin;
    private String seller;

    @BeforeEach
    void openToday() throws Exception {
        admin = bearer(adminToken());
        seller = bearer(tokenOf(RoleName.SELLER));
        var status = send("/api/v1/days", admin, "{\"lines\":[]}")
                .andReturn()
                .getResponse()
                .getStatus();
        assertThat(status).isIn(201, 409);
    }

    @AfterEach
    void reopenTodayAndRemoveTheExpenses() {
        jdbcTemplate.update("update business_days set status = 'OPEN' where status = 'CLOSED'");
        jdbcTemplate.update("delete from expenses");
    }

    @Test
    void expenses_withoutToken_return401() throws Exception {
        for (var url : List.of(EXPENSES + PERIOD, EXPENSES + "/summary" + PERIOD, EXPENSES + "/export" + PERIOD)) {
            mockMvc.perform(get(url))
                    .andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));
        }
        mockMvc.perform(post(EXPENSES).contentType(MediaType.APPLICATION_JSON).content(body("1", "CASH", "STORE")))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void expenses_deliveryDriver_return403() throws Exception {
        var driver = bearer(tokenOf(RoleName.DELIVERY_DRIVER));
        for (var url : List.of(EXPENSES + PERIOD, EXPENSES + "/summary" + PERIOD, EXPENSES + "/export" + PERIOD)) {
            mockMvc.perform(get(url).header(HttpHeaders.AUTHORIZATION, driver)).andExpect(status().isForbidden());
        }
        send(EXPENSES, driver, body("1", "CASH", "STORE"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));
    }

    @Test
    void recordExpense_seller_ignoresTheServerFieldsAndTracesIt() throws Exception {
        // Arrange
        var request = body("15000", "CASH", "STORE")
                .replaceFirst(
                        "\\{",
                        "{\"id\":\"%s\",\"number\":\"X\",\"status\":\"CANCELLED\",\"businessDate\":\"2020-01-01\","
                                .formatted(UUID.randomUUID()));

        // Act
        var id = JsonPath.<String>read(
                send(EXPENSES, seller, request)
                        .andExpect(status().isCreated())
                        .andExpect(jsonPath("$.number").value(org.hamcrest.Matchers.startsWith("DEP-")))
                        .andExpect(jsonPath("$.status").value("VALIDATED"))
                        .andExpect(jsonPath("$.businessDate").value(TODAY.toString()))
                        .andExpect(jsonPath("$.reason").value("déjeuner"))
                        .andExpect(jsonPath("$.beneficiary").isEmpty())
                        .andExpect(jsonPath("$.recordedByName").value("Tiana Ranaivoson"))
                        .andReturn()
                        .getResponse()
                        .getContentAsString(),
                "$.id");

        // Assert
        var traces = jdbcTemplate.queryForObject(
                "select count(*) from journal_entries where resource_type = 'EXPENSE' and action = 'CREATE' "
                        + "and resource_id = ?::uuid",
                Integer.class,
                id);
        assertThat(traces).isEqualTo(1);
    }

    @Test
    void recordExpense_invalidData_returns422() throws Exception {
        var invalid = List.of(
                body("0", "CASH", "STORE"),
                body("-1", "CASH", "STORE"),
                body("10.005", "CASH", "STORE"),
                body("10000000000000", "CASH", "STORE"),
                body("null", "CASH", "STORE"),
                body("1", "CASH", "WAREHOUSE"),
                body("1", "CASH", "STORE").replace(" déjeuner ", "   "),
                body("1", "CASH", "STORE").replace(" déjeuner ", "x".repeat(201)));
        for (var request : invalid) {
            send(EXPENSES, seller, request)
                    .andExpect(status().isUnprocessableContent())
                    .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));
        }
    }

    @Test
    void recordExpense_paymentOnDelivery_returns400() throws Exception {
        send(EXPENSES, seller, body("1", "ON_DELIVERY", "STORE")).andExpect(status().isBadRequest());
    }

    @Test
    void recordExpense_dayClosed_returns409() throws Exception {
        // Arrange
        jdbcTemplate.update("update business_days set status = 'CLOSED' where business_date = ?", TODAY);

        // Act + Assert
        send(EXPENSES, seller, body("1", "CASH", "STORE"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("CONFLICT"));
    }

    @Test
    void closingCash_cashExpense_isTakenOffItsOwnTillOnly() throws Exception {
        // Arrange
        var store = expectedCash("STORE");
        var delivery = expectedCash("DELIVERY");

        // Act
        create("15000", "CASH", "STORE");
        create("7000", "MVOLA", "STORE");

        // Assert
        assertThat(store.subtract(expectedCash("STORE"))).isEqualByComparingTo("15000");
        assertThat(expectedCash("DELIVERY")).isEqualByComparingTo(delivery);
        assertThat(cash("STORE", "cashExpenses")).isEqualByComparingTo("15000");
    }

    @Test
    void recordWithdrawal_seller_lowersTheTillButNotTheNetOfTheDay() throws Exception {
        // Arrange
        var expected = expectedCash("STORE");
        var net = netOfTheDay();

        // Act
        send(EXPENSES, seller, withdrawal("CASH", "\"Le chef\""))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.categoryLabel").value("Décaissement"))
                .andExpect(jsonPath("$.beneficiary").value("Le chef"));

        // Assert
        assertThat(expected.subtract(expectedCash("STORE"))).isEqualByComparingTo("500000");
        assertThat(cash("STORE", "withdrawals")).isEqualByComparingTo("500000");
        assertThat(netOfTheDay()).isEqualByComparingTo(net);
        read("/summary" + PERIOD)
                .andExpect(jsonPath("$.count").value(0))
                .andExpect(jsonPath("$.total").value(0))
                .andExpect(jsonPath("$.withdrawn").value(500000.0));
    }

    @Test
    void recordWithdrawal_notInCashOrToNobody_returns422() throws Exception {
        for (var request :
                List.of(withdrawal("MVOLA", "\"Le chef\""), withdrawal("CASH", "null"), withdrawal("CASH", "\"  \""))) {
            send(EXPENSES, seller, request)
                    .andExpect(status().isUnprocessableContent())
                    .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));
        }
    }

    @Test
    void cancelExpense_administrator_givesTheCashBackOnce() throws Exception {
        // Arrange
        var before = expectedCash("STORE");
        var url = EXPENSES + "/" + create("15000", "CASH", "STORE") + "/cancellation";

        // Act + Assert
        send(url, seller, "{\"reason\":\"doublon\"}").andExpect(status().isForbidden());
        send(url, admin, "{\"reason\":\" \"}").andExpect(status().isUnprocessableContent());
        send(url, admin, "{\"reason\":\"doublon\"}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELLED"))
                .andExpect(jsonPath("$.cancelReason").value("doublon"));
        send(url, admin, "{\"reason\":\"doublon\"}").andExpect(status().isConflict());
        assertThat(expectedCash("STORE")).isEqualByComparingTo(before);
    }

    @Test
    void cancelExpense_dayClosed_returns409() throws Exception {
        // Arrange
        var url = EXPENSES + "/" + create("15000", "CASH", "STORE") + "/cancellation";
        jdbcTemplate.update("update business_days set status = 'CLOSED' where business_date = ?", TODAY);

        // Act + Assert
        send(url, admin, "{\"reason\":\"doublon\"}").andExpect(status().isConflict());
    }

    @Test
    void cancelExpense_unknown_returns404() throws Exception {
        send(EXPENSES + "/" + UUID.randomUUID() + "/cancellation", admin, "{\"reason\":\"x\"}")
                .andExpect(status().isNotFound());
    }

    @Test
    void getExpenses_filtersAndSummary_leaveTheCancelledOnesOutOfTheTotals() throws Exception {
        // Arrange
        create("15000", "CASH", "STORE");
        create("7000", "MVOLA", "STORE");
        var cancelled = create("999", "CASH", "STORE");
        send(EXPENSES + "/" + cancelled + "/cancellation", admin, "{\"reason\":\"x\"}")
                .andExpect(status().isOk());

        // Act + Assert
        read(PERIOD).andExpect(jsonPath("$.totalCount").value(3));
        read(PERIOD + "&status=VALIDATED").andExpect(jsonPath("$.totalCount").value(2));
        read(PERIOD + "&category=TRANSPORT").andExpect(jsonPath("$.totalCount").value(0));
        read(PERIOD + "&search=JEUNER").andExpect(jsonPath("$.totalCount").value(3));
        read("/summary" + PERIOD)
                .andExpect(jsonPath("$.count").value(2))
                .andExpect(jsonPath("$.total").value(22000.0))
                .andExpect(jsonPath("$.cashTotal").value(15000.0));
    }

    @Test
    void getExpenses_invalidPeriodOrSize_isRefused() throws Exception {
        for (var query :
                List.of("?from=2026-12-22&to=2026-12-21", "?from=2026-01-01&to=2027-01-02", PERIOD + "&size=101")) {
            get422(query);
        }
        mockMvc.perform(get(EXPENSES).header(HttpHeaders.AUTHORIZATION, seller)).andExpect(status().isBadRequest());
    }

    @Test
    void exportExpenses_seller_downloadsThePdf() throws Exception {
        create("15000", "CASH", "STORE");

        mockMvc.perform(get(EXPENSES + "/export/pdf" + PERIOD).header(HttpHeaders.AUTHORIZATION, seller))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PDF));
    }

    private void get422(String query) throws Exception {
        mockMvc.perform(get(EXPENSES + query).header(HttpHeaders.AUTHORIZATION, seller))
                .andExpect(status().isUnprocessableContent());
    }

    private ResultActions read(String suffix) throws Exception {
        return mockMvc.perform(get(EXPENSES + suffix).header(HttpHeaders.AUTHORIZATION, seller))
                .andExpect(status().isOk());
    }

    private ResultActions send(String url, String token, String json) throws Exception {
        return mockMvc.perform(post(url)
                .header(HttpHeaders.AUTHORIZATION, token)
                .contentType(MediaType.APPLICATION_JSON)
                .content(json));
    }

    private String create(String amount, String method, String location) throws Exception {
        var json = send(EXPENSES, seller, body(amount, method, location))
                .andExpect(status().isCreated())
                .andReturn()
                .getResponse()
                .getContentAsString();
        return JsonPath.read(json, "$.id");
    }

    private String body(String amount, String method, String location) {
        return """
                {"amount":%s,"category":"MEAL","paymentMethod":"%s","stockLocationId":"%s","reason":" déjeuner "}
                """.formatted(amount, method, location(location)).strip();
    }

    private String withdrawal(String method, String beneficiary) {
        return """
                {"amount":500000,"category":"WITHDRAWAL","paymentMethod":"%s","stockLocationId":"%s",
                "reason":"Remise au chef","beneficiary":%s}
                """.formatted(method, location("STORE"), beneficiary);
    }

    private BigDecimal netOfTheDay() throws Exception {
        var json = mockMvc.perform(get("/api/v1/days/closing/cash").header(HttpHeaders.AUTHORIZATION, admin))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();
        return new BigDecimal(JsonPath.read(json, "$.netTotal").toString());
    }

    private BigDecimal expectedCash(String code) throws Exception {
        return cash(code, "expected");
    }

    private BigDecimal cash(String code, String field) throws Exception {
        var json = mockMvc.perform(get("/api/v1/days/closing/cash").header(HttpHeaders.AUTHORIZATION, admin))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();
        List<Object> values = JsonPath.read(json, "$.locations[?(@.code=='%s')].%s".formatted(code, field));
        return new BigDecimal(values.getFirst().toString());
    }
}
