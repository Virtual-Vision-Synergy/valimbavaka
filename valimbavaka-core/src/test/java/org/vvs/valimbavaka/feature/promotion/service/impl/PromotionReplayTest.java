package org.vvs.valimbavaka.feature.promotion.service.impl;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.vvs.valimbavaka.core.exception.BusinessException;
import org.vvs.valimbavaka.feature.journal.service.JournalService;
import org.vvs.valimbavaka.feature.promotion.domain.Promotion;
import org.vvs.valimbavaka.feature.promotion.domain.PromotionBasketLine;
import org.vvs.valimbavaka.feature.promotion.domain.PromotionDetails;
import org.vvs.valimbavaka.feature.promotion.domain.PromotionDiscount;
import org.vvs.valimbavaka.feature.promotion.domain.PromotionKind;
import org.vvs.valimbavaka.feature.promotion.domain.PromotionPeriod;
import org.vvs.valimbavaka.feature.promotion.domain.PromotionScope;
import org.vvs.valimbavaka.feature.promotion.mapper.PromotionMapper;
import org.vvs.valimbavaka.feature.promotion.repository.PromotionRepository;

/** VTE-18: a sale made during a network cut keeps the promotions of the moment the customer paid. */
@ExtendWith(MockitoExtension.class)
class PromotionReplayTest {

    /** The network is back on 28/12 at 11:00 in Antananarivo; the sale was made the day before at 17:00. */
    private static final Instant NOW = Instant.parse("2026-12-28T08:00:00Z");

    private static final Instant SOLD_AT = Instant.parse("2026-12-27T14:00:00Z");
    private static final LocalDate SALE_DAY = LocalDate.of(2026, 12, 27);
    private static final UUID CHANNEL = UUID.randomUUID();
    private static final List<PromotionBasketLine> TWO_SOAPS =
            List.of(new PromotionBasketLine(UUID.randomUUID(), null, new BigDecimal("8500"), new BigDecimal("2")));

    @Mock
    private PromotionRepository promotionRepository;

    @Mock
    private PromotionMapper promotionMapper;

    @Mock
    private PromotionRules promotionRules;

    @Mock
    private JournalService journalService;

    private PromotionServiceImpl sut;

    @BeforeEach
    void setUp() {
        sut = new PromotionServiceImpl(
                promotionRepository, promotionMapper, promotionRules, journalService, Clock.fixed(NOW, ZoneOffset.UTC));
    }

    @Test
    void priceBasketAt_codeEndedSinceTheSale_stillGivesItsDiscount() {
        // Arrange : last day of the code = day of the sale
        var code = promotion("20", "NOEL20", SALE_DAY, null);
        when(promotionRepository.findByCode("NOEL20")).thenReturn(Optional.of(code));

        // Act
        var discount = sut.priceBasketAt(SOLD_AT, CHANNEL, " noel20 ", TWO_SOAPS);

        // Assert
        assertThat(discount.amount()).isEqualByComparingTo("3400");
    }

    @Test
    void priceBasketAt_codeStoppedAfterTheSale_stillGivesItsDiscount() {
        // Arrange
        var code = promotion("20", "NOEL20", SALE_DAY.plusDays(9), null);
        code.stop(SOLD_AT.plus(Duration.ofMinutes(5)));
        when(promotionRepository.findByCode("NOEL20")).thenReturn(Optional.of(code));

        // Act + Assert
        assertThat(sut.priceBasketAt(SOLD_AT, CHANNEL, "NOEL20", TWO_SOAPS).amount())
                .isEqualByComparingTo("3400");
    }

    @Test
    void priceBasketAt_codeStoppedBeforeTheSale_isRefused() {
        // Arrange
        var code = promotion("20", "NOEL20", SALE_DAY.plusDays(9), null);
        code.stop(SOLD_AT.minus(Duration.ofMinutes(5)));
        when(promotionRepository.findByCode("NOEL20")).thenReturn(Optional.of(code));

        // Act + Assert
        assertThatThrownBy(() -> sut.priceBasketAt(SOLD_AT, CHANNEL, "NOEL20", TWO_SOAPS))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("expiré");
    }

    @Test
    void priceBasketAt_codeEndedBeforeTheSale_isRefused() {
        // Arrange
        var code = promotion("20", "NOEL20", SALE_DAY.minusDays(1), null);
        when(promotionRepository.findByCode("NOEL20")).thenReturn(Optional.of(code));

        // Act + Assert
        assertThatThrownBy(() -> sut.priceBasketAt(SOLD_AT, CHANNEL, "NOEL20", TWO_SOAPS))
                .isInstanceOf(BusinessException.class);
    }

    @Test
    void priceBasketAt_limitReachedSinceTheSale_stillGivesTheDiscountOfTheCode() {
        // Arrange : a limit of 0 use is reached from the start
        var code = promotion("20", "NOEL20", SALE_DAY, 0);
        when(promotionRepository.findByCode("NOEL20")).thenReturn(Optional.of(code));

        // Act + Assert
        assertThat(sut.priceBasketAt(SOLD_AT, CHANNEL, "NOEL20", TWO_SOAPS).amount())
                .isEqualByComparingTo("3400");
    }

    @Test
    void priceBasketAt_automaticPromotionOfTheSaleDay_winsWhenItGivesMore() {
        // Arrange : code 10 % = 1 700 Ar against 15 % = 2 550 Ar
        var code = promotion("10", "NOEL20", SALE_DAY, null);
        when(promotionRepository.findByCode("NOEL20")).thenReturn(Optional.of(code));
        var automatic = promotion("15", null, SALE_DAY, null);
        when(promotionRepository.findAutomaticActiveAt(SOLD_AT, SALE_DAY)).thenReturn(List.of(automatic));

        // Act + Assert
        assertThat(sut.priceBasketAt(SOLD_AT, CHANNEL, "NOEL20", TWO_SOAPS).amount())
                .isEqualByComparingTo("2550");
        assertThat(sut.priceBasketAt(SOLD_AT, CHANNEL, null, TWO_SOAPS).amount())
                .isEqualByComparingTo("2550");
    }

    @Test
    void priceBasketAt_tillClockInTheFuture_usesThePromotionsOfNow() {
        // Act
        var discount = sut.priceBasketAt(NOW.plus(Duration.ofDays(400)), CHANNEL, null, TWO_SOAPS);

        // Assert
        assertThat(discount).isEqualTo(PromotionDiscount.NONE);
        verify(promotionRepository).findAutomaticActiveAt(NOW, LocalDate.of(2026, 12, 28));
    }

    @Test
    void priceBasketAt_emptyBasketWithoutCode_returnsNoneWithoutReadingThePromotions() {
        // Act + Assert
        assertThat(sut.priceBasketAt(SOLD_AT, CHANNEL, null, List.of())).isEqualTo(PromotionDiscount.NONE);
        verify(promotionRepository, never()).findAutomaticActiveAt(any(), any());
    }

    private static Promotion promotion(String percent, String code, LocalDate endsOn, Integer usageLimit) {
        return Promotion.create(new PromotionDetails(
                "Noël",
                null,
                PromotionKind.PERCENT,
                new BigDecimal(percent),
                code,
                PromotionScope.ALL,
                Set.of(),
                new PromotionPeriod(SALE_DAY.minusDays(10), endsOn),
                Set.of(CHANNEL),
                usageLimit));
    }
}
