package org.vvs.valimbavaka.feature.inventory.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.UUID;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;

import com.jayway.jsonpath.JsonPath;

import org.vvs.valimbavaka.feature.stock.controller.StockApiTestSupport;
import org.vvs.valimbavaka.feature.stock.domain.StockMovementType;
import org.vvs.valimbavaka.feature.user.domain.RoleName;

/** INV-04: an article being counted in a location is neither sold nor taken back there until the closing. */
class InventorySaleHoldIT extends StockApiTestSupport {

    private static final String INVENTORIES = "/api/v1/inventories";

    private UUID rangeId;
    private UUID soapId;
    private UUID sellerId;

    @BeforeEach
    void openDayAndStockASoap() throws Exception {
        cancelSessions();
        endAutomaticPromotions();
        assertThat(send("/api/v1/days", "{\"lines\":[]}")
                        .andReturn()
                        .getResponse()
                        .getStatus())
                .isIn(201, 409);
        tokenOf(RoleName.SELLER);
        sellerId = jdbcTemplate.queryForObject(
                "select u.id from users u join roles r on r.id = u.role_id where r.name = 'SELLER'"
                        + " and u.is_active order by u.created_at desc limit 1",
                UUID.class);
        rangeId = UUID.randomUUID();
        jdbcTemplate.update(
                "insert into product_ranges (id, code, label) values (?, ?, 'Gamme vente bloquée')",
                rangeId,
                "HOLD-" + rangeId.toString().substring(0, 8));
        soapId = createArticle(uniqueName());
        jdbcTemplate.update("update articles set range_id = ? where id = ?", rangeId, soapId);
        move(soapId, "STORE", StockMovementType.RECEIPT, "10");
    }

    /** The database is shared by the tests: a session left in progress would hold their sales. */
    @AfterEach
    void cancelSessions() {
        jdbcTemplate.update("update inventory_sessions set status = 'CANCELLED' where status = 'IN_PROGRESS'");
    }

    @Test
    void createSale_articleBeingCounted_returns409UntilTheClosing() throws Exception {
        // Arrange
        var sessionId = openSession("STORE");

        // Act
        sell(soapId)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("CONFLICT"))
                .andExpect(jsonPath("$.detail").value(containsString("Inventaire en cours")));

        // Assert
        assertThat(stock()).isEqualByComparingTo("10");
        countAndClose(sessionId);
        sell(soapId).andExpect(status().isCreated());
        assertThat(stock()).isEqualByComparingTo("9");
    }

    @Test
    void cancelSession_articleBeingCounted_canBeSoldAgainAndStockIsUnchanged() throws Exception {
        // Arrange
        var sessionId = openSession("STORE");
        sell(soapId).andExpect(status().isConflict());

        // Act
        send(INVENTORIES + "/" + sessionId + "/cancel", "")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELLED"))
                .andExpect(jsonPath("$.closedAt").doesNotExist());

        // Assert
        assertThat(stock()).isEqualByComparingTo("10");
        sell(soapId).andExpect(status().isCreated());
        send(INVENTORIES + "/" + sessionId + "/cancel", "").andExpect(status().isConflict());
        openSession("STORE");
    }

    @Test
    void createSale_articleOutsideTheSession_isAccepted() throws Exception {
        // Arrange
        openSession("STORE");
        var oilId = createArticle(uniqueName());
        move(oilId, "STORE", StockMovementType.RECEIPT, "5");

        // Act + Assert
        sell(oilId).andExpect(status().isCreated());
    }

    @Test
    void createSale_sessionInAnotherLocation_isAccepted() throws Exception {
        // Arrange
        openSession("WAREHOUSE");

        // Act + Assert
        sell(soapId).andExpect(status().isCreated());
    }

    @Test
    void issueCreditNote_articleBeingCounted_returns409AndKeepsTheStock() throws Exception {
        // Arrange
        var sale = sell(soapId).andExpect(status().isCreated()).andReturn();
        String saleId = JsonPath.read(sale.getResponse().getContentAsString(), "$.id");
        var invoiceId = jdbcTemplate.queryForObject(
                "select id from invoices where sale_id = ?", UUID.class, UUID.fromString(saleId));
        openSession("STORE");

        // Act
        send("/api/v1/invoices/" + invoiceId + "/credit-note", "{\"reason\":\"Produit abîmé\"}")
                .andExpect(status().isConflict());

        // Assert
        assertThat(stock()).isEqualByComparingTo("9");
    }

    private ResultActions send(String url, String body) throws Exception {
        return mockMvc.perform(post(url)
                .header(HttpHeaders.AUTHORIZATION, bearer(adminToken()))
                .contentType(MediaType.APPLICATION_JSON)
                .content(body));
    }

    private ResultActions sell(UUID articleId) throws Exception {
        var channelId = jdbcTemplate.queryForObject("select id from sales_channels where code = 'STORE'", UUID.class);
        return send("/api/v1/sales", """
                {"salesChannelId":"%s","sellerId":"%s","paymentMethod":"CASH",
                 "lines":[{"articleId":"%s","quantity":1}]}
                """.formatted(channelId, sellerId, articleId));
    }

    private String openSession(String locationCode) throws Exception {
        var adminId = jdbcTemplate.queryForObject("select id from users where email = ?", UUID.class, ADMIN_EMAIL);
        var tomorrow = LocalDate.now(ZoneId.of("Indian/Antananarivo")).plusDays(1);
        var opened = send(INVENTORIES, """
                {"locationId":"%s","scope":"RANGE","rangeId":"%s","responsibleId":"%s","countDate":"%s"}
                """.formatted(location(locationCode), rangeId, adminId, tomorrow))
                .andExpect(status().isCreated())
                .andReturn();
        return JsonPath.read(opened.getResponse().getContentAsString(), "$.id");
    }

    private void countAndClose(String sessionId) throws Exception {
        var lineId = jdbcTemplate.queryForObject(
                "select id from inventory_lines where session_id = ?", UUID.class, UUID.fromString(sessionId));
        mockMvc.perform(put(INVENTORIES + "/" + sessionId + "/lines/" + lineId + "/count")
                        .header(HttpHeaders.AUTHORIZATION, bearer(adminToken()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"countedQuantity\":10}"))
                .andExpect(status().isOk());
        send(INVENTORIES + "/" + sessionId + "/close", "").andExpect(status().isOk());
    }

    private BigDecimal stock() {
        return jdbcTemplate.queryForObject(
                "select coalesce(sum(quantity), 0) from stock_movements where article_id = ? and location_id = ?",
                BigDecimal.class,
                soapId,
                location("STORE"));
    }
}
