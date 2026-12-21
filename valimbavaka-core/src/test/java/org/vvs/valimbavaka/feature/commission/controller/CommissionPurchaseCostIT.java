package org.vvs.valimbavaka.feature.commission.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;

import com.jayway.jsonpath.JsonPath;

import org.vvs.valimbavaka.feature.stock.controller.StockApiTestSupport;
import org.vvs.valimbavaka.feature.stock.domain.StockMovementType;
import org.vvs.valimbavaka.feature.user.domain.RoleName;
import org.vvs.valimbavaka.feature.user.domain.SellerTerms;
import org.vvs.valimbavaka.feature.user.domain.User;
import org.vvs.valimbavaka.feature.user.domain.UserProfile;
import org.vvs.valimbavaka.feature.user.repository.RoleRepository;
import org.vvs.valimbavaka.feature.user.repository.UserRepository;

/**
 * COM-02 (client decision of 21/12/2026): an article without cost on its sheet takes the unit cost of its last
 * validated supplier receipt; without any, it brings no margin and the commission says so. The channel rule gives
 * 20 % of the margin; an article sells for 8 500 Ar.
 */
class CommissionPurchaseCostIT extends StockApiTestSupport {

    private static final String RECEIPTS = "/api/v1/stocks/receipts";

    @Autowired
    private RoleRepository roleRepository;

    @Autowired
    private UserRepository userRepository;

    private UUID channelId;
    private UUID sellerId;

    /** A sale needs today's day opened (JR-01); another test class may have removed it. */
    @BeforeEach
    void openTodayWithAMarginRuleOfTwentyPercent() throws Exception {
        assertThat(adminPost("/api/v1/days", "{\"lines\":[]}")
                        .andReturn()
                        .getResponse()
                        .getStatus())
                .isIn(201, 409);
        endAutomaticPromotions();
        channelId = UUID.randomUUID();
        var code = "IT-" + channelId.toString().substring(0, 8);
        jdbcTemplate.update("insert into sales_channels (id, code, label) values (?, ?, ?)", channelId, code, code);
        var role = roleRepository.findByName(RoleName.SELLER).orElseThrow();
        var profile = new UserProfile("vendeuse-" + UUID.randomUUID() + "@valimbavaka.mg", "Miora", "Rakoto");
        var terms = new SellerTerms(channelId, new BigDecimal("5.00"));
        sellerId = userRepository
                .save(User.create(profile, "{noop}inutilisé", role, terms))
                .getId();
        var rule = "{\"name\":\"Marge %s\",\"salesChannelId\":\"%s\",\"rate\":20,\"base\":\"MARGIN\"}"
                .formatted(UUID.randomUUID(), channelId);
        created(adminPost("/api/v1/commission-rules", rule));
    }

    /** The test channels are deactivated: a sale only reads the first 100 active channels. */
    @AfterEach
    void deactivateTestChannels() {
        jdbcTemplate.update("update sales_channels set is_active = false where code like 'IT-%'");
    }

    @Test
    void createSale_articleWithoutCostButReceived_usesAndFreezesTheLastValidatedReceiptCost() throws Exception {
        // Arrange : reçu à 2 000 puis à 3 000 Ar ; la réception à 9 000 Ar est contre-passée
        var articleId = createArticle(uniqueName(), "null");
        receive(articleId, "2000");
        receive(articleId, "3000");
        var mistake = receive(articleId, "9000");
        adminPost(RECEIPTS + "/" + mistake + "/reverse", "{\"reason\":\"Erreur de prix\"}")
                .andExpect(status().isOk());

        // Act
        var saleId = createSale(articleId);

        // Assert : (8 500 − 3 000) × 20 % = 1 100 Ar
        commissions()
                .andExpect(jsonPath("$.items[0].baseAmount").value(5500.0))
                .andExpect(jsonPath("$.items[0].amount").value(1100.0))
                .andExpect(jsonPath("$.items[0].costMissing").value(false));
        assertThat(frozenCost(saleId)).isEqualByComparingTo("3000");
    }

    @Test
    void createSale_noCostAnywhere_commissionIsZeroAndFlaggedInTheListAndInTheDetail() throws Exception {
        // Arrange
        var articleId = createArticle(uniqueName(), "null");

        // Act
        var saleId = createSale(articleId);

        // Assert
        commissions()
                .andExpect(jsonPath("$.items[0].baseAmount").value(0.0))
                .andExpect(jsonPath("$.items[0].amount").value(0.0))
                .andExpect(jsonPath("$.items[0].costMissing").value(true));
        mockMvc.perform(get("/api/v1/sales/" + saleId + "/detail")
                        .header(HttpHeaders.AUTHORIZATION, bearer(adminToken())))
                .andExpect(jsonPath("$.commission.costMissing").value(true));
        assertThat(frozenCost(saleId)).isNull();
    }

    @Test
    void recalculate_costKnownSinceTheSale_correctsTheCommissionWithoutRewritingTheSale() throws Exception {
        // Arrange : vendue sans coût, réceptionnée ensuite à 3 000 Ar
        var articleId = createArticle(uniqueName(), "null");
        var saleId = createSale(articleId);
        receive(articleId, "3000");

        // Act
        var today = LocalDate.now();
        adminPost(
                        "/api/v1/commissions/recalculation",
                        "{\"sellerId\":\"%s\",\"from\":\"%s\",\"to\":\"%s\"}"
                                .formatted(sellerId, today.minusDays(2), today.plusDays(2)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.updatedCount").value(1));

        // Assert
        commissions()
                .andExpect(jsonPath("$.items[0].amount").value(1100.0))
                .andExpect(jsonPath("$.items[0].costMissing").value(false));
        assertThat(frozenCost(saleId)).isNull();
    }

    private ResultActions commissions() throws Exception {
        return mockMvc.perform(get("/api/v1/commissions")
                        .param("sellerId", sellerId.toString())
                        .header(HttpHeaders.AUTHORIZATION, bearer(adminToken())))
                .andExpect(status().isOk());
    }

    private BigDecimal frozenCost(UUID saleId) {
        var sql = "select unit_cost from sale_lines where sale_id = ?";
        return jdbcTemplate.queryForObject(sql, BigDecimal.class, saleId);
    }

    private UUID receive(UUID articleId, String unitCost) throws Exception {
        var supplier = "{\"name\":\"%s\",\"type\":\"LOCAL\"}".formatted(uniqueName());
        var supplierId = created(adminPost("/api/v1/suppliers", supplier));
        var line = "{\"articleId\":\"%s\",\"quantity\":5,\"unitCost\":%s}".formatted(articleId, unitCost);
        return created(adminPost(RECEIPTS, "{\"supplierId\":\"%s\",\"lines\":[%s]}".formatted(supplierId, line)));
    }

    private UUID createSale(UUID articleId) throws Exception {
        move(articleId, "STORE", StockMovementType.RECEIPT, "10");
        var line = "{\"articleId\":\"%s\",\"quantity\":1}".formatted(articleId);
        var body = "{\"salesChannelId\":\"%s\",\"sellerId\":\"%s\",\"paymentMethod\":\"CASH\",\"lines\":[%s]}"
                .formatted(channelId, sellerId, line);
        return created(adminPost("/api/v1/sales", body));
    }

    private ResultActions adminPost(String url, String body) throws Exception {
        return mockMvc.perform(post(url)
                .header(HttpHeaders.AUTHORIZATION, bearer(adminToken()))
                .contentType(MediaType.APPLICATION_JSON)
                .content(body));
    }

    private static UUID created(ResultActions result) throws Exception {
        var json =
                result.andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        return UUID.fromString(JsonPath.read(json, "$.id"));
    }
}
