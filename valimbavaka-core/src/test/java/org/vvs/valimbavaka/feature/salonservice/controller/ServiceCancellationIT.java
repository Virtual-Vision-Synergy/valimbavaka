package org.vvs.valimbavaka.feature.salonservice.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.test.web.servlet.ResultActions;

import com.jayway.jsonpath.JsonPath;

import org.vvs.valimbavaka.feature.user.domain.RoleName;

/** SRV-05: money of the salon services in the closing, and their cancellation by the administrator. */
class ServiceCancellationIT extends ServiceRecordApiTestSupport {

    private static final String CASH = "/api/v1/days/closing/cash";

    @Test
    void recordService_cashAndMobileMoney_enterTheShopTillOnly() throws Exception {
        // Arrange
        var serviceId = createService("[]");
        var expected = cash("STORE", "expected");
        var other = cash("STORE", "otherMethods");
        var salon = cash(SALON, "expected");

        // Act
        record(adminToken(), body(serviceId, "[]", ""));
        record(adminToken(), body(serviceId, "[]", ",\"paymentMethod\":\"MVOLA\""));

        // Assert
        assertThat(cash("STORE", "expected").subtract(expected)).isEqualByComparingTo("35000");
        assertThat(cash("STORE", "otherMethods").subtract(other)).isEqualByComparingTo("35000");
        assertThat(cash(SALON, "expected")).isEqualByComparingTo(salon);
    }

    @Test
    void recordService_beforeThePaymentMethodExisted_staysOutOfTheCash() throws Exception {
        // Arrange
        var expected = cash("STORE", "expected");
        var recordId = record(adminToken(), body(createService("[]"), "[]", ""));

        // Act
        jdbcTemplate.update("update service_records set payment_method = null where id = ?", recordId);

        // Assert
        assertThat(cash("STORE", "expected")).isEqualByComparingTo(expected);
        read(RECORDS + "/" + recordId).andExpect(jsonPath("$.paymentMethod").isEmpty());
    }

    @Test
    void recordService_unknownPaymentMethod_returns400() throws Exception {
        send(RECORDS, adminToken(), body(UUID.randomUUID(), "[]", ",\"paymentMethod\":\"ON_DELIVERY\""))
                .andExpect(status().isBadRequest());
    }

    @Test
    void recordService_dayClosed_returns409AndWritesNothing() throws Exception {
        // Arrange
        var serviceId = createService("[]");
        closeToday();

        // Act + Assert
        send(RECORDS, adminToken(), body(serviceId, "[]", ""))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("CONFLICT"));
        var records = jdbcTemplate.queryForObject(
                "select count(*) from service_records where salon_service_id = ?", Integer.class, serviceId);
        assertThat(records).isZero();
    }

    @Test
    void recordService_aboveTheRecipe_isRecordedAndFlagged() throws Exception {
        // Arrange
        var oil = insertArticle("Huile " + UUID.randomUUID());
        receive(oil, SALON, "1");
        var serviceId = createService(products(oil, "0.015"));

        // Act + Assert
        send(RECORDS, adminToken(), body(serviceId, products(oil, "0.150"), ""))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.aboveRecipe").value(true))
                .andExpect(jsonPath("$.products[0].aboveRecipe").value(true))
                .andExpect(jsonPath("$.products[0].recipeQuantity").value(0.015));
        assertThat(balance(oil, SALON)).isEqualByComparingTo("0.850");
    }

    @Test
    void cancelService_administrator_putsBackStockMoneyAndCommissionOnce() throws Exception {
        // Arrange
        var oil = insertArticle("Huile " + UUID.randomUUID());
        receive(oil, SALON, "1");
        var expected = cash("STORE", "expected");
        var seller = tokenOf(createUser(RoleName.SELLER));
        var recordId = record(seller, body(createService(products(oil, "0.015")), "null", ""));
        assertThat(commissionStatus(recordId)).isEqualTo("CALCULATED");

        // Act
        cancel(adminToken(), recordId, "Saisie deux fois")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELLED"))
                .andExpect(jsonPath("$.cancelReason").value("Saisie deux fois"))
                .andExpect(jsonPath("$.cancelledAt").isNotEmpty());

        // Assert
        cancel(adminToken(), recordId, "encore").andExpect(status().isConflict());
        assertThat(balance(oil, SALON)).isEqualByComparingTo("1");
        assertThat(cash("STORE", "expected")).isEqualByComparingTo(expected);
        assertThat(commissionStatus(recordId)).isEqualTo("CANCELLED");
        var traces = jdbcTemplate.queryForList(
                "select description from journal_entries where resource_id = ? and action = 'CANCEL'"
                        + " and resource_type = 'SERVICE_RECORD'",
                String.class,
                recordId);
        assertThat(traces).singleElement().asString().contains("Saisie deux fois");
    }

    @Test
    void cancelService_dayClosed_returns409AndKeepsTheService() throws Exception {
        // Arrange
        var recordId = record(adminToken(), body(createService("[]"), "[]", ""));
        closeToday();

        // Act + Assert
        cancel(adminToken(), recordId, "trop tard")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value(containsString("clôturée")));
        read(RECORDS + "/" + recordId).andExpect(jsonPath("$.status").value("VALIDATED"));
    }

    @Test
    void cancelService_withoutToken_returns401() throws Exception {
        mockMvc.perform(postJson(RECORDS + "/" + UUID.randomUUID() + "/cancellation", "{\"reason\":\"x\"}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void cancelService_seller_returns403() throws Exception {
        // Arrange
        var seller = tokenOf(createUser(RoleName.SELLER));
        var recordId = record(seller, body(createService("[]"), "[]", ""));

        // Act + Assert
        cancel(seller, recordId, "erreur").andExpect(status().isForbidden());
        read(RECORDS + "/" + recordId).andExpect(jsonPath("$.status").value("VALIDATED"));
    }

    @Test
    void cancelService_blankOrTooLongReason_returns422() throws Exception {
        // Arrange
        var recordId = record(adminToken(), body(createService("[]"), "[]", ""));

        // Act + Assert
        for (var reason : List.of(" ", "x".repeat(201))) {
            cancel(adminToken(), recordId, reason)
                    .andExpect(status().isUnprocessableContent())
                    .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));
        }
    }

    @Test
    void cancelService_unknownId_returns404() throws Exception {
        cancel(adminToken(), UUID.randomUUID(), "x").andExpect(status().isNotFound());
    }

    @Test
    void getServiceRecords_ofOneDay_keepsTheCancelledOnes() throws Exception {
        // Arrange
        var recordId = record(adminToken(), body(createService("[]"), "[]", ""));
        cancel(adminToken(), recordId, "doublon").andExpect(status().isOk());
        var number =
                jdbcTemplate.queryForObject("select number from service_records where id = ?", String.class, recordId);
        var today = LocalDate.now(ZoneId.of("Indian/Antananarivo"));

        // Act + Assert
        read(RECORDS + "?search=" + number + "&date=" + today)
                .andExpect(jsonPath("$.totalCount").value(1))
                .andExpect(jsonPath("$.items[0].status").value("CANCELLED"));
        read(RECORDS + "?search=" + number + "&date=2000-01-01")
                .andExpect(jsonPath("$.totalCount").value(0));
    }

    private void closeToday() {
        jdbcTemplate.update("update business_days set status = 'CLOSED' where status = 'OPEN'");
    }

    private String commissionStatus(UUID recordId) {
        return jdbcTemplate.queryForObject(
                "select status from commissions where source_type = 'SERVICE_RECORD' and source_id = ?",
                String.class,
                recordId);
    }

    private BigDecimal cash(String code, String field) throws Exception {
        var json = read(CASH).andReturn().getResponse().getContentAsString();
        List<Number> values = JsonPath.read(json, "$.locations[?(@.code=='%s')].%s".formatted(code, field));
        return new BigDecimal(values.getFirst().toString());
    }

    private ResultActions read(String url) throws Exception {
        return mockMvc.perform(get(url).header(HttpHeaders.AUTHORIZATION, bearer(adminToken())))
                .andExpect(status().isOk());
    }

    private ResultActions send(String url, String token, String json) throws Exception {
        return mockMvc.perform(postJson(url, json).header(HttpHeaders.AUTHORIZATION, bearer(token)));
    }

    private ResultActions cancel(String token, UUID recordId, String reason) throws Exception {
        return send(RECORDS + "/" + recordId + "/cancellation", token, "{\"reason\":\"%s\"}".formatted(reason));
    }

    private UUID record(String token, String json) throws Exception {
        var response = send(RECORDS, token, json)
                .andExpect(status().isCreated())
                .andReturn()
                .getResponse()
                .getContentAsString();
        return UUID.fromString(JsonPath.read(response, "$.id"));
    }

    private static String products(UUID articleId, String quantity) {
        return "[{\"articleId\":\"%s\",\"quantity\":%s}]".formatted(articleId, quantity);
    }

    private static String body(UUID serviceId, String products, String extra) {
        return "{\"salonServiceId\":\"%s\",\"products\":%s%s}".formatted(serviceId, products, extra);
    }
}
