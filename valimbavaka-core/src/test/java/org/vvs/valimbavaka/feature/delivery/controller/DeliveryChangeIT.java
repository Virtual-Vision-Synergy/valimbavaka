package org.vvs.valimbavaka.feature.delivery.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;

import org.vvs.valimbavaka.feature.stock.domain.StockMovementType;
import org.vvs.valimbavaka.feature.user.domain.RoleName;

/** LIV-09: the administrator changes or cancels an order that has not left yet. */
class DeliveryChangeIT extends DeliveryApiTestSupport {

    private static final String REASON = "{\"reason\":\"Le client a renoncé\"}";

    @Test
    void updateOrder_administrator_movesTheOrderToTheEndOfTheOtherRound() throws Exception {
        // Arrange
        var token = adminToken();
        var articleId = createArticle(uniqueName());
        var newDriverId = createDriver();
        createdOrderId(token, body(newDriverId, tomorrow(), line(articleId, "1")));
        var orderId = createdOrderId(token, body(createDriver(), today(), line(articleId, "1")));

        // Act + Assert
        update(token, orderId, change(newDriverId, tomorrow()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.driverId").value(newDriverId.toString()))
                .andExpect(jsonPath("$.scheduledDate").value(tomorrow().toString()))
                .andExpect(jsonPath("$.stopNumber").value(2))
                .andExpect(jsonPath("$.address").value("Lot 3, Analakely"))
                .andExpect(jsonPath("$.customerPhone").value("033 11 222 33"));
        assertThat(journalLine(orderId, "UPDATE"))
                .contains("adresse, téléphone")
                .doesNotContain("Analakely")
                .doesNotContain("033");
    }

    @Test
    void updateOrder_forbiddenFieldsInTheBody_areIgnored() throws Exception {
        // Arrange
        var token = adminToken();
        var driverId = createDriver();
        var orderId = createdOrderId(token, body(driverId, today(), line(createArticle(uniqueName()), "1")));
        var forged = change(driverId, today()).replaceFirst("\\{", "{\"status\":\"DELIVERED\",\"amount\":1,");

        // Act + Assert
        update(token, orderId, forged)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("TO_PREPARE"))
                .andExpect(jsonPath("$.amount").value(8500.0));
    }

    @Test
    void updateOrder_dayInThePast_returns422() throws Exception {
        // Arrange
        var token = adminToken();
        var driverId = createDriver();
        var orderId = createdOrderId(token, body(driverId, today(), line(createArticle(uniqueName()), "1")));

        // Act + Assert
        update(token, orderId, change(driverId, today().minusDays(1))).andExpect(status().isUnprocessableContent());
    }

    @Test
    void updateOrder_cancelledOrder_returns409() throws Exception {
        // Arrange
        var token = adminToken();
        var driverId = createDriver();
        var orderId = createdOrderId(token, body(driverId, today(), line(createArticle(uniqueName()), "1")));
        cancel(token, orderId, REASON).andExpect(status().isOk());

        // Act + Assert
        update(token, orderId, change(driverId, tomorrow())).andExpect(status().isConflict());
    }

    @Test
    void updateOrder_sellerOrNoToken_isRefused() throws Exception {
        // Arrange
        var body = change(UUID.randomUUID(), today());

        // Act + Assert
        update(tokenOf(RoleName.SELLER), UUID.randomUUID(), body).andExpect(status().isForbidden());
        mockMvc.perform(put(DELIVERIES + "/" + UUID.randomUUID())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void cancelOrder_goodsNotLeft_keepsTheStockAndTracesTheReason() throws Exception {
        // Arrange
        var token = adminToken();
        var articleId = createArticle(uniqueName());
        move(articleId, "DELIVERY", StockMovementType.RECEIPT, "3");
        var orderId = createdOrderId(token, body(createDriver(), today(), line(articleId, "2")));

        // Act
        cancel(token, orderId, REASON)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELLED"))
                .andExpect(jsonPath("$.cancellationReason").value("Le client a renoncé"));

        // Assert
        assertThat(balance(articleId, "DELIVERY")).isEqualByComparingTo("3");
        assertThat(journalLine(orderId, "CANCEL")).endsWith("Motif : Le client a renoncé");
    }

    @Test
    void cancelOrder_goodsAlreadyMoved_returnsThemToTheWarehouse() throws Exception {
        // Arrange
        var token = adminToken();
        var articleId = createArticle(uniqueName());
        move(articleId, "DELIVERY", StockMovementType.RECEIPT, "3");
        var orderId = createdOrderId(token, body(createDriver(), today(), line(articleId, "2")));

        // Act
        cancel(token, orderId, "{\"reason\":\"Doublon\",\"goodsLeft\":true}").andExpect(status().isOk());

        // Assert
        assertThat(balance(articleId, "DELIVERY")).isEqualByComparingTo("1");
        assertThat(balance(articleId, "WAREHOUSE")).isEqualByComparingTo("2");
    }

    @Test
    void cancelOrder_blankReason_returns422() throws Exception {
        // Arrange
        var token = adminToken();
        var orderId = createdOrderId(token, body(createDriver(), today(), line(createArticle(uniqueName()), "1")));

        // Act + Assert
        cancel(token, orderId, "{\"reason\":\"  \"}").andExpect(status().isUnprocessableContent());
    }

    @Test
    void cancelOrder_unknownOrder_returns404() throws Exception {
        cancel(adminToken(), UUID.randomUUID(), REASON).andExpect(status().isNotFound());
    }

    @Test
    void cancelOrder_driverOrSeller_returns403() throws Exception {
        cancel(tokenOf(RoleName.SELLER), UUID.randomUUID(), REASON).andExpect(status().isForbidden());
        cancel(tokenOfDriver(createDriver()), UUID.randomUUID(), REASON).andExpect(status().isForbidden());
    }

    private ResultActions update(String token, UUID orderId, String body) throws Exception {
        return mockMvc.perform(put(DELIVERIES + "/" + orderId)
                .header(HttpHeaders.AUTHORIZATION, bearer(token))
                .contentType(MediaType.APPLICATION_JSON)
                .content(body));
    }

    private ResultActions cancel(String token, UUID orderId, String body) throws Exception {
        return mockMvc.perform(post(DELIVERIES + "/" + orderId + "/cancel")
                .header(HttpHeaders.AUTHORIZATION, bearer(token))
                .contentType(MediaType.APPLICATION_JSON)
                .content(body));
    }

    private static String change(UUID driverId, LocalDate day) {
        return """
                {"driverId":"%s","scheduledDate":"%s","customerPhone":"033 11 222 33","address":"Lot 3, Analakely"}
                """.formatted(driverId, day);
    }

    private String journalLine(UUID orderId, String action) {
        return jdbcTemplate.queryForObject(
                "select description from journal_entries where resource_type = 'DELIVERY_ORDER' and resource_id = ? "
                        + "and action = ?",
                String.class,
                orderId,
                action);
    }

    private BigDecimal balance(UUID articleId, String locationCode) {
        return jdbcTemplate.queryForObject(
                "select coalesce(sum(quantity), 0) from stock_movements where article_id = ? and location_id = ?",
                BigDecimal.class,
                articleId,
                location(locationCode));
    }

    private static LocalDate today() {
        return LocalDate.now(BUSINESS_ZONE);
    }
}
