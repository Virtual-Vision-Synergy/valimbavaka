package org.vvs.valimbavaka.feature.dayclosing.service.impl;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.vvs.valimbavaka.feature.stock.domain.StockMovementCommand;
import org.vvs.valimbavaka.feature.stock.domain.StockMovementType;
import org.vvs.valimbavaka.feature.stock.dto.StockMovementTotalRDto;
import org.vvs.valimbavaka.feature.stock.service.StockDayLedgerService;
import org.vvs.valimbavaka.feature.stock.service.StockMovementService;

@ExtendWith(MockitoExtension.class)
class ClosingStockCorrectorTest {

    /** 22:30 UTC: already the next day in Madagascar. */
    private static final Instant NOW = Instant.parse("2026-11-11T22:30:00Z");

    private static final Instant EVENING = Instant.parse("2026-11-11T20:50:00Z");

    private static final LocalDate TODAY = LocalDate.of(2026, 11, 12);

    @Mock
    private StockMovementService stockMovementService;

    @Mock
    private StockDayLedgerService stockDayLedgerService;

    private ClosingStockCorrector sut;

    @BeforeEach
    void setUp() {
        sut = new ClosingStockCorrector(stockMovementService, stockDayLedgerService, Clock.fixed(NOW, ZoneOffset.UTC));
    }

    @Test
    void correct_today_recordsOnlyTheLinesThatChangeTheStock() {
        // Arrange
        var missing = correction("-2");
        var unchanged = correction("0.000");
        var found = correction("1");

        // Act
        var corrected = sut.correct(TODAY, List.of(missing, unchanged, found));

        // Assert
        assertThat(corrected).isEqualTo(2);
        verify(stockMovementService).recordAll(List.of(missing.movement(), found.movement()));
    }

    @Test
    void correct_forgottenDay_leavesTheArticlesThatMovedSince() {
        // Arrange: one article was sold and taken back this morning, its total is zero but it moved
        var still = correction("-2").movement();
        var moved = correction("-1").movement();
        var midnight = Instant.parse("2026-11-11T21:00:00Z");
        when(stockDayLedgerService.getMovementTotals(midnight, NOW, Set.of(still.locationId(), moved.locationId())))
                .thenReturn(List.of(new StockMovementTotalRDto(
                        moved.articleId(), moved.locationId(), StockMovementType.SALE, BigDecimal.ZERO)));

        // Act
        var corrected = sut.correct(
                TODAY.minusDays(1), List.of(new ClosingCorrection(still, NOW), new ClosingCorrection(moved, NOW)));

        // Assert
        assertThat(corrected).isEqualTo(1);
        verify(stockMovementService).recordAll(List.of(still));
    }

    @Test
    void correct_countedBeforeMidnightAndLockedAfter_keepsTheGapDespiteANewSale() {
        // Arrange: both counted in the evening; one sold this morning, the other already set right by an inventory
        var sold = correction("-3");
        var inventoried = correction("-1");
        when(stockDayLedgerService.getMovementTotals(any(), any(), any()))
                .thenReturn(
                        List.of(total(sold, StockMovementType.SALE), total(inventoried, StockMovementType.INVENTORY)));

        // Act
        var corrected = sut.correct(TODAY.minusDays(1), List.of(sold, inventoried));

        // Assert
        assertThat(corrected).isEqualTo(1);
        verify(stockMovementService).recordAll(List.of(sold.movement()));
    }

    private static StockMovementTotalRDto total(ClosingCorrection correction, StockMovementType type) {
        var movement = correction.movement();
        return new StockMovementTotalRDto(movement.articleId(), movement.locationId(), type, BigDecimal.ONE.negate());
    }

    private static ClosingCorrection correction(String quantity) {
        var movement = new StockMovementCommand(
                UUID.randomUUID(),
                UUID.randomUUID(),
                StockMovementType.INVENTORY,
                new BigDecimal(quantity),
                UUID.randomUUID());
        return new ClosingCorrection(movement, EVENING);
    }
}
