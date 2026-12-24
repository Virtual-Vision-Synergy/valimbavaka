package org.vvs.valimbavaka.feature.transfer.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.matchesPattern;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;

import com.jayway.jsonpath.JsonPath;

import org.vvs.valimbavaka.feature.stock.controller.StockApiTestSupport;
import org.vvs.valimbavaka.feature.stock.domain.StockMovementType;
import org.vvs.valimbavaka.feature.user.domain.RoleName;

/** TRF-03: the administrator or a seller records a manual transfer between two locations; the stock moves with it. */
class ManualTransferIT extends StockApiTestSupport {

    private static final String TRANSFERS = "/api/v1/transfers";

    @Test
    void createTransfer_warehouseToStore_returns201AndMovesTheStock() throws Exception {
        // Arrange
        var articleId = createArticle(uniqueName());
        weighInKilograms(articleId);
        move(articleId, "WAREHOUSE", StockMovementType.RECEIPT, "10");

        // Act
        var result = transfer(adminToken(), body("WAREHOUSE", "STORE", line(articleId, "2.125")))
                .andExpect(status().isCreated())
                .andExpect(header().exists(HttpHeaders.LOCATION))
                .andExpect(jsonPath("$.status").value("VALIDATED"))
                .andExpect(jsonPath("$.origin").value("MANUAL"))
                .andExpect(jsonPath("$.number").value(matchesPattern("TRF-\\d{4,}")))
                .andExpect(jsonPath("$.lines[0].quantity").value(2.125))
                .andReturn();

        // Assert
        assertThat(balance(articleId, "WAREHOUSE")).isEqualByComparingTo("7.875");
        assertThat(balance(articleId, "STORE")).isEqualByComparingTo("2.125");
        var transferId = UUID.fromString(idOf(result.getResponse().getContentAsString()));
        var description = jdbcTemplate.queryForObject(
                "select description from journal_entries where resource_type = 'TRANSFER' and resource_id = ? "
                        + "and action = 'CREATE'",
                String.class,
                transferId);
        assertThat(description).startsWith("Transfert TRF-").contains("1 article(s), 2,125 unité(s)");
    }

    @Test
    void createTransfer_toTheStore_isTransferredInTheClosingWithoutGap() throws Exception {
        // Arrange
        openToday();
        var articleId = createArticle(uniqueName());
        move(articleId, "WAREHOUSE", StockMovementType.RECEIPT, "10");

        // Act
        transfer(adminToken(), body("WAREHOUSE", "STORE", line(articleId, "6"))).andExpect(status().isCreated());
        transfer(adminToken(), body("STORE", "DELIVERY", line(articleId, "2"))).andExpect(status().isCreated());

        // Assert
        assertClosingLine(articleId, "STORE", 4.0);
        assertClosingLine(articleId, "DELIVERY", 2.0);
    }

    @Test
    void createTransfer_withSellerRole_returns201AndMovesTheStock() throws Exception {
        // Arrange
        var articleId = createArticle(uniqueName());
        move(articleId, "WAREHOUSE", StockMovementType.RECEIPT, "10");

        // Act
        transfer(tokenOf(RoleName.SELLER), body("WAREHOUSE", "STORE", line(articleId, "4")))
                .andExpect(status().isCreated());

        // Assert
        assertThat(balance(articleId, "WAREHOUSE")).isEqualByComparingTo("6");
        assertThat(balance(articleId, "STORE")).isEqualByComparingTo("4");
    }

    @Test
    void createTransfer_sellerBackToTheWarehouse_returns403AndMovesNothing() throws Exception {
        // Arrange : un transfert vers l'entrepôt est un retour de stock, réservé à l'administrateur
        var articleId = createArticle(uniqueName());
        move(articleId, "STORE", StockMovementType.RECEIPT, "10");

        // Act
        transfer(tokenOf(RoleName.SELLER), body("STORE", "WAREHOUSE", line(articleId, "4")))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));

        // Assert
        assertThat(balance(articleId, "STORE")).isEqualByComparingTo("10");
    }

    @Test
    void createTransfer_withDeliveryDriverRole_returns403() throws Exception {
        transfer(tokenOf(RoleName.DELIVERY_DRIVER), body("WAREHOUSE", "STORE", line(UUID.randomUUID(), "1")))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));
    }

    @Test
    void createTransfer_withoutToken_returns401() throws Exception {
        mockMvc.perform(post(TRANSFERS)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body("STORE", "WAREHOUSE", line(UUID.randomUUID(), "1"))))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));
    }

    @Test
    void createTransfer_massAssignmentOfIdNumberAndStatus_isIgnored() throws Exception {
        // Arrange
        var articleId = createArticle(uniqueName());
        move(articleId, "STORE", StockMovementType.RECEIPT, "1");
        var forcedId = UUID.randomUUID();
        var body = """
                {"id":"%s","number":"TRF-9999","status":"RETURN","origin":"MORNING",
                 "fromLocationId":"%s","toLocationId":"%s","lines":[%s]}
                """.formatted(forcedId, location("STORE"), location("WAREHOUSE"), line(articleId, "1"));

        // Act + Assert
        transfer(adminToken(), body)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(not(forcedId.toString())))
                .andExpect(jsonPath("$.number").value(not("TRF-9999")))
                .andExpect(jsonPath("$.status").value("VALIDATED"))
                .andExpect(jsonPath("$.origin").value("MANUAL"));
    }

    @Test
    void createTransfer_insufficientStockOnOneLine_returns409AndMovesNothing() throws Exception {
        // Arrange
        var stocked = createArticle(uniqueName());
        var empty = createArticle(uniqueName());
        move(stocked, "STORE", StockMovementType.RECEIPT, "5");
        var body = body("STORE", "WAREHOUSE", line(stocked, "2") + "," + line(empty, "1"));

        // Act + Assert
        transfer(adminToken(), body)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("CONFLICT"));
        assertThat(balance(stocked, "STORE")).isEqualByComparingTo("5");
        var transfers = jdbcTemplate.queryForObject(
                "select count(*) from transfer_lines where article_id = ?", Integer.class, stocked);
        assertThat(transfers).isZero();
    }

    @Test
    void createTransfer_sameOriginAndDestination_returns422() throws Exception {
        assertValidationFailed(body("STORE", "STORE", line(createArticle(uniqueName()), "1")));
    }

    @Test
    void createTransfer_noLine_returns422() throws Exception {
        assertValidationFailed(body("STORE", "WAREHOUSE", ""));
    }

    @Test
    void createTransfer_zeroQuantity_returns422() throws Exception {
        assertValidationFailed(body("STORE", "WAREHOUSE", line(createArticle(uniqueName()), "0")));
    }

    @Test
    void createTransfer_quantityWithFourDecimals_returns422() throws Exception {
        assertValidationFailed(body("STORE", "WAREHOUSE", line(createArticle(uniqueName()), "1.0005")));
    }

    @Test
    void createTransfer_sameArticleTwice_returns422() throws Exception {
        var articleId = createArticle(uniqueName());
        move(articleId, "STORE", StockMovementType.RECEIPT, "5");
        assertValidationFailed(body("STORE", "WAREHOUSE", line(articleId, "1") + "," + line(articleId, "2")));
    }

    @Test
    void createTransfer_unknownLocation_returns422() throws Exception {
        var body = """
                {"fromLocationId":"%s","toLocationId":"%s","lines":[%s]}
                """.formatted(UUID.randomUUID(), location("WAREHOUSE"), line(createArticle(uniqueName()), "1"));
        assertValidationFailed(body);
    }

    @Test
    void createTransfer_unknownArticle_returns404() throws Exception {
        transfer(adminToken(), body("STORE", "WAREHOUSE", line(UUID.randomUUID(), "1")))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"));
    }

    @Test
    void createTransfer_replayedWithSameIdempotencyKey_recordsOneTransfer() throws Exception {
        // Arrange
        var articleId = createArticle(uniqueName());
        move(articleId, "STORE", StockMovementType.RECEIPT, "3");
        var body = body("STORE", "WAREHOUSE", line(articleId, "3"));
        var key = UUID.randomUUID().toString();
        var token = adminToken();

        // Act
        var first = mockMvc.perform(post(TRANSFERS)
                        .header(HttpHeaders.AUTHORIZATION, bearer(token))
                        .header("Idempotency-Key", key)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isCreated())
                .andReturn();
        mockMvc.perform(post(TRANSFERS)
                        .header(HttpHeaders.AUTHORIZATION, bearer(token))
                        .header("Idempotency-Key", key)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isCreated())
                .andExpect(header().string("Idempotency-Replayed", "true"))
                .andExpect(jsonPath("$.id").value(idOf(first.getResponse().getContentAsString())));

        // Assert
        assertThat(balance(articleId, "STORE")).isEqualByComparingTo("0");
        assertThat(balance(articleId, "WAREHOUSE")).isEqualByComparingTo("3");
    }

    private void assertClosingLine(UUID articleId, String code, double expected) throws Exception {
        var json = mockMvc.perform(get("/api/v1/days/closing").header(HttpHeaders.AUTHORIZATION, bearer(adminToken())))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();
        var path = "$.locations[?(@.code=='%s')].lines[?(@.articleId=='%s')]".formatted(code, articleId);
        List<Map<String, Object>> lines = JsonPath.read(json, path);
        assertThat(lines).hasSize(1);
        for (var field : List.of("transferred", "theoretical", "systemStock")) {
            assertThat(((Number) lines.getFirst().get(field)).doubleValue()).isEqualTo(expected);
        }
        assertThat(((Number) lines.getFirst().get("gap")).doubleValue()).isZero();
    }

    /** Opens today's day if no other test class did (201), tolerates the one already open (409). */
    private void openToday() throws Exception {
        var status = mockMvc.perform(post("/api/v1/days")
                        .header(HttpHeaders.AUTHORIZATION, bearer(adminToken()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"lines\":[]}"))
                .andReturn()
                .getResponse()
                .getStatus();
        assertThat(status).isIn(201, 409);
    }

    private ResultActions transfer(String token, String body) throws Exception {
        return mockMvc.perform(post(TRANSFERS)
                .header(HttpHeaders.AUTHORIZATION, bearer(token))
                .contentType(MediaType.APPLICATION_JSON)
                .content(body));
    }

    private void assertValidationFailed(String body) throws Exception {
        transfer(adminToken(), body)
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));
    }

    private String body(String fromCode, String toCode, String lines) {
        return """
                {"fromLocationId":"%s","toLocationId":"%s","lines":[%s],"note":"Réassort"}
                """.formatted(location(fromCode), location(toCode), lines);
    }

    private static String line(UUID articleId, String quantity) {
        return "{\"articleId\":\"%s\",\"quantity\":%s}".formatted(articleId, quantity);
    }

    private static String idOf(String json) {
        return JsonPath.read(json, "$.id");
    }

    private BigDecimal balance(UUID articleId, String locationCode) {
        return jdbcTemplate.queryForObject(
                "select coalesce(sum(quantity), 0) from stock_movements where article_id = ? and location_id = ?",
                BigDecimal.class,
                articleId,
                location(locationCode));
    }
}
