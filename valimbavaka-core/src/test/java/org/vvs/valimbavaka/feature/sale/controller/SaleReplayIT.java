package org.vvs.valimbavaka.feature.sale.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Set;
import java.util.UUID;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;

import org.vvs.valimbavaka.feature.promotion.domain.Promotion;
import org.vvs.valimbavaka.feature.promotion.domain.PromotionDetails;
import org.vvs.valimbavaka.feature.promotion.domain.PromotionKind;
import org.vvs.valimbavaka.feature.promotion.domain.PromotionPeriod;
import org.vvs.valimbavaka.feature.promotion.domain.PromotionScope;
import org.vvs.valimbavaka.feature.promotion.repository.PromotionRepository;
import org.vvs.valimbavaka.feature.stock.controller.StockApiTestSupport;
import org.vvs.valimbavaka.feature.stock.domain.StockMovementType;
import org.vvs.valimbavaka.feature.user.domain.RoleName;

/**
 * VTE-18: a sale made two days ago during a network cut, sent again today, gets the promotions of the day it was made.
 * The seller sells 2 soaps at 8 500 Ar = 17 000 Ar.
 */
class SaleReplayIT extends StockApiTestSupport {

    private static final Instant TWO_DAYS_AGO = Instant.now().minus(Duration.ofDays(2));
    private static final LocalDate SALE_DAY = LocalDate.ofInstant(TWO_DAYS_AGO, ZoneId.of("Indian/Antananarivo"));
    private static final String TRACES =
            "select count(*) from journal_entries where resource_type = 'SALE' and action = 'UPDATE' "
                    + "and description like '%sans réseau%' and resource_id in "
                    + "(select sale_id from sale_lines where article_id = ?)";
    private static final String BODY = """
            {"salesChannelId":"%s","sellerId":"%s","paymentMethod":"CASH","lines":[{"articleId":"%s","quantity":2}],
             "displayedTotal":%s%s}
            """;

    @Autowired
    private PromotionRepository promotionRepository;

    private String seller;
    private UUID sellerId;
    private UUID soap;

    @BeforeEach
    void openTodayAndStock() throws Exception {
        var status = mockMvc.perform(post("/api/v1/days")
                        .header(HttpHeaders.AUTHORIZATION, bearer(adminToken()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"lines\":[]}"))
                .andReturn()
                .getResponse()
                .getStatus();
        assertThat(status).isIn(201, 409);
        endAutomaticPromotions();
        seller = bearer(tokenOf(RoleName.SELLER));
        sellerId = jdbcTemplate.queryForObject(
                "select u.id from users u join roles r on r.id = u.role_id where r.name = 'SELLER' "
                        + "order by u.created_at desc limit 1",
                UUID.class);
        soap = createArticle(uniqueName());
        move(soap, "STORE", StockMovementType.RECEIPT, "60");
    }

    @AfterEach
    void endThePromotionsOfTheTest() {
        endAutomaticPromotions();
    }

    @Test
    void createSale_codeEndedDuringTheCut_isAcceptedAtThePricePaid() throws Exception {
        // Arrange
        var code = save("20", newCode(), null);

        // Act
        replay(TWO_DAYS_AGO, "13600", code.getCode())
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.total").value(13600.0));

        // Assert
        assertThat(usageCount(code)).isEqualTo(1);
        assertThat(traces()).isZero();
    }

    @Test
    void createSale_sameCodeOnASaleMadeNow_isStillRefused() throws Exception {
        // Arrange
        var code = save("20", newCode(), null);

        // Act + Assert
        replay(null, "13600", code.getCode()).andExpect(status().isUnprocessableContent());
    }

    @Test
    void createSale_limitOfTheCodeReachedDuringTheCut_isAcceptedAndCounted() throws Exception {
        // Arrange
        var code = save("20", newCode(), 1);
        jdbcTemplate.update("update promotions set usage_count = 1 where id = ?", code.getId());

        // Act
        replay(TWO_DAYS_AGO, "13600", code.getCode())
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.total").value(13600.0));

        // Assert
        assertThat(usageCount(code)).isEqualTo(2);
    }

    @Test
    void createSale_automaticPromotionEndedOrStoppedDuringTheCut_isStillApplied() throws Exception {
        // Arrange
        var promotion = save("10", null, null);
        jdbcTemplate.update("update promotions set stopped_at = now() where id = ?", promotion.getId());

        // Act + Assert
        replay(TWO_DAYS_AGO, "15300", null)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.total").value(15300.0));
        assertThat(traces()).isZero();
    }

    @Test
    void createSale_priceChangedDuringTheCut_isRecordedAtTheServerPriceAndTraced() throws Exception {
        // Act
        replay(TWO_DAYS_AGO, "16000", null)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.total").value(17000.0));

        // Assert
        assertThat(traces()).isEqualTo(1);
    }

    @Test
    void createSale_displayedTotalOnASaleMadeNow_neverSetsThePriceNorTracesAnything() throws Exception {
        // Act
        replay(null, "1", null)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.total").value(17000.0));

        // Assert
        assertThat(traces()).isZero();
    }

    @Test
    void createSale_negativeDisplayedTotal_isRefused() throws Exception {
        replay(TWO_DAYS_AGO, "-1", null).andExpect(status().isUnprocessableContent());
    }

    private ResultActions replay(Instant enteredAt, String displayedTotal, String code) throws Exception {
        var promoCode = code == null ? "" : ",\"promoCode\":\"" + code + "\"";
        var channel = jdbcTemplate.queryForObject("select id from sales_channels where code = 'STORE'", UUID.class);
        var request = post("/api/v1/sales")
                .header(HttpHeaders.AUTHORIZATION, seller)
                .header("Idempotency-Key", UUID.randomUUID().toString())
                .contentType(MediaType.APPLICATION_JSON)
                .content(BODY.formatted(channel, sellerId, soap, displayedTotal, promoCode));
        if (enteredAt != null) {
            request.header("X-Entered-At", enteredAt.toString()).header("X-Late-Entry", "accepted");
        }
        return mockMvc.perform(request);
    }

    private static String newCode() {
        return "VT18" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
    }

    /** Promotion on the soap of the test, whose last day is the day of the sale. */
    private Promotion save(String percent, String code, Integer usageLimit) {
        var channel = jdbcTemplate.queryForObject("select id from sales_channels where code = 'STORE'", UUID.class);
        return promotionRepository.save(Promotion.create(new PromotionDetails(
                "Coupure " + uniqueName(),
                null,
                PromotionKind.PERCENT,
                new BigDecimal(percent),
                code,
                PromotionScope.ARTICLES,
                Set.of(soap),
                new PromotionPeriod(SALE_DAY.minusDays(5), SALE_DAY),
                Set.of(channel),
                usageLimit)));
    }

    private Integer usageCount(Promotion promotion) {
        return jdbcTemplate.queryForObject(
                "select usage_count from promotions where id = ?", Integer.class, promotion.getId());
    }

    private Integer traces() {
        return jdbcTemplate.queryForObject(TRACES, Integer.class, soap);
    }
}
