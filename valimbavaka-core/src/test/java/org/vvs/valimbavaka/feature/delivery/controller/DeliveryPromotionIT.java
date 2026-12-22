package org.vvs.valimbavaka.feature.delivery.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Set;
import java.util.UUID;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;

import com.jayway.jsonpath.JsonPath;

import org.vvs.valimbavaka.feature.promotion.domain.Promotion;
import org.vvs.valimbavaka.feature.promotion.domain.PromotionDetails;
import org.vvs.valimbavaka.feature.promotion.domain.PromotionKind;
import org.vvs.valimbavaka.feature.promotion.domain.PromotionPeriod;
import org.vvs.valimbavaka.feature.promotion.domain.PromotionScope;
import org.vvs.valimbavaka.feature.promotion.repository.PromotionRepository;
import org.vvs.valimbavaka.feature.stock.domain.StockMovementType;

/** LIV-01, LIV-03, PRO-02: the promotion of the delivery channel is agreed with the order and kept by its sale. */
class DeliveryPromotionIT extends DeliveryApiTestSupport {

    @Autowired
    private PromotionRepository promotionRepository;

    private UUID driverId;
    private UUID soap;
    private @Nullable UUID promotionId;

    @BeforeEach
    void openTodayAndStock() throws Exception {
        var result = mockMvc.perform(post("/api/v1/days")
                        .header(HttpHeaders.AUTHORIZATION, bearer(adminToken()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"lines\":[]}"))
                .andReturn();
        assertThat(result.getResponse().getStatus()).isIn(201, 409);
        driverId = createDriver();
        soap = createArticle(uniqueName());
        move(soap, "DELIVERY", StockMovementType.RECEIPT, "10");
    }

    /** The promotion of the test must not reach the sales of the next test classes. */
    @AfterEach
    void endThePromotion() {
        endAutomaticPromotions();
    }

    @Test
    void createOrder_itemAmountPromotionOnDelivery_takesItOffEachUnit() throws Exception {
        // Arrange : 2 × 8 500 = 17 000 Ar, 2 × 1 000 Ar off
        promotionId = savePromotion("DELIVERY", null);

        // Act + Assert
        createOrder(adminToken(), body(driverId, today(), line(soap, "2")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.amount").value(15000.0))
                .andExpect(jsonPath("$.discountAmount").value(2000.0))
                .andExpect(jsonPath("$.promotionId").value(String.valueOf(promotionId)));
    }

    @Test
    void createOrder_promotionOfTheStoreOnly_givesNoDiscount() throws Exception {
        // Arrange
        promotionId = savePromotion("STORE", null);

        // Act + Assert
        createOrder(adminToken(), body(driverId, today(), line(soap, "2")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.amount").value(17000.0))
                .andExpect(jsonPath("$.discountAmount").value(0.0))
                .andExpect(jsonPath("$.promotionId").doesNotExist());
    }

    @Test
    void markDelivered_promotionEndedSinceTheOrder_sellsAtTheAgreedAmount() throws Exception {
        // Arrange
        promotionId = savePromotion("DELIVERY", null);
        var orderId = createdOrderId(adminToken(), body(driverId, today(), line(soap, "2")));
        endAutomaticPromotions();

        // Act
        var saleId = deliver(orderId);

        // Assert
        var sale = jdbcTemplate.queryForMap(
                "select subtotal, discount_amount, total, promotion_id from sales where id = ?", saleId);
        assertThat((BigDecimal) sale.get("subtotal")).isEqualByComparingTo("17000");
        assertThat((BigDecimal) sale.get("discount_amount")).isEqualByComparingTo("2000");
        assertThat((BigDecimal) sale.get("total")).isEqualByComparingTo("15000");
        assertThat(sale.get("promotion_id")).isEqualTo(promotionId);
        var usage = jdbcTemplate.queryForObject(
                "select usage_count from promotions where id = ?", Integer.class, promotionId);
        assertThat(usage).isEqualTo(1);
    }

    @Test
    void markDelivered_usageLimitReachedSinceTheOrder_stillDelivers() throws Exception {
        // Arrange
        promotionId = savePromotion("DELIVERY", 1);
        var orderId = createdOrderId(adminToken(), body(driverId, today(), line(soap, "1")));
        jdbcTemplate.update("update promotions set usage_count = 1 where id = ?", promotionId);

        // Act
        var saleId = deliver(orderId);

        // Assert
        var total = jdbcTemplate.queryForObject("select total from sales where id = ?", BigDecimal.class, saleId);
        assertThat(total).isEqualByComparingTo("7500");
    }

    private UUID deliver(UUID orderId) throws Exception {
        var result = mockMvc.perform(post(DELIVERIES + "/" + orderId + "/deliver")
                        .header(HttpHeaders.AUTHORIZATION, bearer(tokenOfDriver(driverId))))
                .andExpect(status().isOk())
                .andReturn();
        return UUID.fromString(JsonPath.read(result.getResponse().getContentAsString(), "$.saleId"));
    }

    private UUID savePromotion(String channelCode, @Nullable Integer usageLimit) {
        var channelId =
                jdbcTemplate.queryForObject("select id from sales_channels where code = ?", UUID.class, channelCode);
        var details = new PromotionDetails(
                "Promo " + uniqueName(),
                null,
                PromotionKind.ITEM_AMOUNT,
                new BigDecimal("1000"),
                null,
                PromotionScope.ARTICLES,
                Set.of(soap),
                new PromotionPeriod(today(), today().plusDays(10)),
                Set.of(channelId),
                usageLimit);
        return promotionRepository.save(Promotion.create(details)).getId();
    }

    private static LocalDate today() {
        return LocalDate.now(BUSINESS_ZONE);
    }
}
