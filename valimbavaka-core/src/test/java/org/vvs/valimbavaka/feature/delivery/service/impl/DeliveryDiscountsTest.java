package org.vvs.valimbavaka.feature.delivery.service.impl;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.vvs.valimbavaka.feature.article.domain.ArticleType;
import org.vvs.valimbavaka.feature.article.domain.ArticleUnit;
import org.vvs.valimbavaka.feature.article.dto.ArticleRDto;
import org.vvs.valimbavaka.feature.article.service.ArticleService;
import org.vvs.valimbavaka.feature.delivery.domain.DeliveryDiscount;
import org.vvs.valimbavaka.feature.delivery.domain.DeliveryOrderLineCommand;
import org.vvs.valimbavaka.feature.promotion.domain.PromotionBasketLine;
import org.vvs.valimbavaka.feature.promotion.domain.PromotionDiscount;
import org.vvs.valimbavaka.feature.promotion.service.PromotionService;
import org.vvs.valimbavaka.feature.referential.service.ReferentialService;

/** LIV-01, PRO-02: the discount of an order to deliver comes from the promotions of the delivery channel. */
@ExtendWith(MockitoExtension.class)
class DeliveryDiscountsTest {

    private static final UUID CHANNEL = UUID.randomUUID();
    private static final UUID SOAP = UUID.randomUUID();
    private static final UUID RANGE = UUID.randomUUID();
    private static final BigDecimal TWO = new BigDecimal("2");
    private static final BigDecimal PRICE = new BigDecimal("8500.00");
    private static final List<DeliveryOrderLineCommand> LINES = List.of(new DeliveryOrderLineCommand(SOAP, TWO, PRICE));

    @Mock
    private PromotionService promotionService;

    @Mock
    private ArticleService articleService;

    @Mock
    private ReferentialService referentialService;

    private DeliveryDiscounts sut;

    @BeforeEach
    void setUp() {
        sut = new DeliveryDiscounts(promotionService, articleService, referentialService);
    }

    @Test
    void of_promotionOfTheDeliveryChannel_keepsItsDiscountAndShares() {
        // Arrange
        var promotionId = UUID.randomUUID();
        var amount = new BigDecimal("10000.00");
        when(referentialService.findSalesChannelId("DELIVERY")).thenReturn(Optional.of(CHANNEL));
        when(articleService.getArticlesByIds(List.of(SOAP))).thenReturn(List.of(soap()));
        when(promotionService.priceBasket(CHANNEL, List.of(new PromotionBasketLine(SOAP, RANGE, PRICE, TWO))))
                .thenReturn(new PromotionDiscount(promotionId, "Fêtes", amount, Map.of(SOAP, amount)));

        // Act
        var discount = sut.of(LINES);

        // Assert
        assertThat(discount).isEqualTo(new DeliveryDiscount(promotionId, amount, Map.of(SOAP, amount)));
    }

    @Test
    void of_deliveryChannelMissing_givesNoDiscount() {
        // Arrange
        when(referentialService.findSalesChannelId("DELIVERY")).thenReturn(Optional.empty());

        // Act
        var discount = sut.of(LINES);

        // Assert
        assertThat(discount).isEqualTo(DeliveryDiscount.NONE);
        verifyNoInteractions(promotionService, articleService);
    }

    private static ArticleRDto soap() {
        return new ArticleRDto(
                SOAP,
                "ART-0031",
                "Savon noir 100 g",
                null,
                ArticleType.FINISHED,
                RANGE,
                ArticleUnit.PIECE,
                null,
                PRICE,
                BigDecimal.TEN,
                null,
                true,
                Instant.EPOCH,
                Instant.EPOCH,
                0);
    }
}
