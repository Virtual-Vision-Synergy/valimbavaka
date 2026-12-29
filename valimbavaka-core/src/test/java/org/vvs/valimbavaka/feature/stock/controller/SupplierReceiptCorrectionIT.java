package org.vvs.valimbavaka.feature.stock.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.util.UUID;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import com.jayway.jsonpath.JsonPath;

import org.vvs.valimbavaka.feature.stock.domain.StockMovementType;
import org.vvs.valimbavaka.feature.user.domain.RoleName;

class SupplierReceiptCorrectionIT extends StockApiTestSupport {

    private static final String RECEIPTS = STOCKS + "/receipts";

    @Test
    void correct_unitsAlreadyInTheStore_movesOnlyTheDifferenceWhereTheyAre() throws Exception {
        // Arrange: 100 received instead of 10, 95 already transferred to the store
        var token = adminToken();
        var articleId = createArticle(uniqueName());
        var receiptId = createReceipt(articleId, "100", token);
        move(articleId, "WAREHOUSE", StockMovementType.TRANSFER, "-95");
        move(articleId, "STORE", StockMovementType.TRANSFER, "95");

        // Act + Assert
        mockMvc.perform(correct(receiptId, correction(articleId, "10", "3120.5", null), token))
                .andExpect(status().isConflict());
        mockMvc.perform(correct(receiptId, correction(articleId, "10", "3120.5", location("STORE")), token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.lines[0].quantity").value(10));
        assertThat(balance(articleId, "STORE")).isEqualByComparingTo("5");
        assertThat(balance(articleId, "WAREHOUSE")).isEqualByComparingTo("5");
        assertThat(traces(receiptId, "UPDATE")).isEqualTo(1L);
    }

    @Test
    void reverse_afterACorrectionInAnotherLocation_leavesNothingOfTheReceiptAnywhere() throws Exception {
        // Arrange: 10 received in the warehouse, 5 more found in the store
        var token = adminToken();
        var articleId = createArticle(uniqueName());
        var receiptId = createReceipt(articleId, "10", token);
        mockMvc.perform(correct(receiptId, correction(articleId, "15", "3120.5", location("STORE")), token))
                .andExpect(status().isOk());

        // Act
        mockMvc.perform(reverse(receiptId, "{\"reason\":\"Erreur\"}", token)).andExpect(status().isOk());

        // Assert
        assertThat(balance(articleId, "WAREHOUSE")).isEqualByComparingTo("0");
        assertThat(balance(articleId, "STORE")).isEqualByComparingTo("0");
    }

    @Test
    void correct_costOnly_returnsTheCostOfTheSheetForTheOffer() throws Exception {
        // Arrange
        var token = adminToken();
        var articleId = createArticle(uniqueName());
        var receiptId = createReceipt(articleId, "10", token);

        // Act + Assert
        mockMvc.perform(correct(receiptId, correction(articleId, "10", "3500", null), token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.lines[0].unitCost").value(3500))
                .andExpect(jsonPath("$.lines[0].articleCost").value(3120.5));
        assertThat(balance(articleId, "WAREHOUSE")).isEqualByComparingTo("10");
    }

    @ParameterizedTest
    @CsvSource({"10, Rien ne change", "-1, Quantité négative", "2.5, Fraction de pièce", "5, ' '"})
    void correct_invalidRequest_returns422AndMovesNothing(String quantity, String reason) throws Exception {
        // Arrange
        var token = adminToken();
        var articleId = createArticle(uniqueName());
        var receiptId = createReceipt(articleId, "10", token);
        var body = correction(articleId, quantity, "3120.5", null).replace("Erreur de saisie", reason);

        // Act + Assert
        mockMvc.perform(correct(receiptId, body, token)).andExpect(status().isUnprocessableContent());
        assertThat(balance(articleId, "WAREHOUSE")).isEqualByComparingTo("10");
    }

    @Test
    void correct_reversedReceiptOrUnknownArticle_returns409And404() throws Exception {
        // Arrange
        var token = adminToken();
        var articleId = createArticle(uniqueName());
        var receiptId = createReceipt(articleId, "10", token);

        // Act + Assert
        mockMvc.perform(correct(receiptId, correction(UUID.randomUUID(), "5", "3120.5", null), token))
                .andExpect(status().isNotFound());
        mockMvc.perform(reverse(receiptId, "{\"reason\":\"Erreur\"}", token)).andExpect(status().isOk());
        mockMvc.perform(correct(receiptId, correction(articleId, "5", "3120.5", null), token))
                .andExpect(status().isConflict());
    }

    @Test
    void correct_withSellerRole_returns403() throws Exception {
        var body = correction(UUID.randomUUID(), "5", "1", null);

        mockMvc.perform(correct(UUID.randomUUID(), body, tokenOf(RoleName.SELLER)))
                .andExpect(status().isForbidden());
    }

    @Test
    void correct_withoutToken_returns401() throws Exception {
        mockMvc.perform(post(RECEIPTS + "/" + UUID.randomUUID() + "/corrections")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void reverse_receiptOfAnOrder_reopensItSoThatItCanBeReceivedAgain() throws Exception {
        // Arrange: 40 ordered, 35 received
        var token = adminToken();
        var articleId = createArticle(uniqueName());
        var orderId = generateRestockOrder(articleId, token);
        var body = """
                {"supplierId":"%s","restockOrderId":"%s","lines":[{"articleId":"%s","quantity":35,"unitCost":3000}]}
                """.formatted(createSupplier(token), orderId, articleId);
        var received = mockMvc.perform(receive(body, token))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.shortages[0].orderedQuantity").value(40.0))
                .andExpect(jsonPath("$.shortages[0].receivedQuantity").value(35))
                .andReturn();

        // Act
        mockMvc.perform(reverse(idOf(received), "{\"reason\":\"Mauvais bon\"}", token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.shortages").isEmpty());

        // Assert
        mockMvc.perform(receive(body, token)).andExpect(status().isCreated());
        mockMvc.perform(receive(body, token)).andExpect(status().isConflict());
        assertThat(balance(articleId, "WAREHOUSE")).isEqualByComparingTo("35");
    }

    @Test
    void receive_bySeller_neverShowsTheCostOfTheSheet() throws Exception {
        // Arrange
        var articleId = createArticle(uniqueName());
        var body = receiptBody(createSupplier(adminToken()), articleId, "3");

        // Act + Assert
        mockMvc.perform(receive(body, tokenOf(RoleName.SELLER)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.lines[0].unitCost").value(nullValue()))
                .andExpect(jsonPath("$.lines[0].articleCost").value(nullValue()));
    }

    private static MockHttpServletRequestBuilder correct(UUID receiptId, String body, String token) {
        return post(RECEIPTS + "/" + receiptId + "/corrections")
                .header(HttpHeaders.AUTHORIZATION, bearer(token))
                .contentType(MediaType.APPLICATION_JSON)
                .content(body);
    }

    private static String correction(UUID articleId, String quantity, String cost, @Nullable UUID locationId) {
        var location = locationId == null ? "null" : "\"" + locationId + "\"";
        return """
                {"articleId":"%s","quantity":%s,"unitCost":%s,"locationId":%s,"reason":"Erreur de saisie"}
                """.formatted(articleId, quantity, cost, location);
    }

    private UUID createSupplier(String token) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/v1/suppliers")
                        .header(HttpHeaders.AUTHORIZATION, bearer(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"%s\",\"type\":\"LOCAL\"}".formatted(uniqueName())))
                .andExpect(status().isCreated())
                .andReturn();
        return idOf(result);
    }

    private UUID createReceipt(UUID articleId, String quantity, String token) throws Exception {
        var result = mockMvc.perform(receive(receiptBody(createSupplier(token), articleId, quantity), token))
                .andExpect(status().isCreated())
                .andReturn();
        return idOf(result);
    }

    private UUID generateRestockOrder(UUID articleId, String token) throws Exception {
        var result = mockMvc.perform(post(STOCKS + "/restock-orders")
                        .header(HttpHeaders.AUTHORIZATION, bearer(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"articleIds\":[\"%s\"]}".formatted(articleId)))
                .andExpect(status().isCreated())
                .andReturn();
        return idOf(result);
    }

    private static MockHttpServletRequestBuilder receive(String body, String token) {
        return post(RECEIPTS)
                .header(HttpHeaders.AUTHORIZATION, bearer(token))
                .contentType(MediaType.APPLICATION_JSON)
                .content(body);
    }

    private static MockHttpServletRequestBuilder reverse(UUID receiptId, String body, String token) {
        return post(RECEIPTS + "/" + receiptId + "/reverse")
                .header(HttpHeaders.AUTHORIZATION, bearer(token))
                .contentType(MediaType.APPLICATION_JSON)
                .content(body);
    }

    private static String receiptBody(UUID supplierId, UUID articleId, String quantity) {
        return """
                {"supplierId":"%s","lines":[{"articleId":"%s","quantity":%s,"unitCost":3120.5}]}
                """.formatted(supplierId, articleId, quantity);
    }

    private static UUID idOf(MvcResult result) throws Exception {
        return UUID.fromString(JsonPath.read(result.getResponse().getContentAsString(), "$.id"));
    }

    private BigDecimal balance(UUID articleId, String locationCode) {
        return jdbcTemplate.queryForObject(
                "select coalesce(sum(quantity), 0) from stock_movements where article_id = ? and location_id = ?",
                BigDecimal.class,
                articleId,
                location(locationCode));
    }

    private Long traces(UUID receiptId, String action) {
        return jdbcTemplate.queryForObject(
                "select count(*) from journal_entries where resource_type = 'SUPPLIER_RECEIPT' and resource_id = ?"
                        + " and action = ?",
                Long.class,
                receiptId,
                action);
    }
}
