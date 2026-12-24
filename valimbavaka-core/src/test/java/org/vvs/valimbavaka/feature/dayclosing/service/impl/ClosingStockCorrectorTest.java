package org.vvs.valimbavaka.feature.dayclosing.service.impl;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.vvs.valimbavaka.feature.stock.domain.StockMovementCommand;
import org.vvs.valimbavaka.feature.stock.domain.StockMovementType;
import org.vvs.valimbavaka.feature.stock.service.StockMovementService;

@ExtendWith(MockitoExtension.class)
class ClosingStockCorrectorTest {

    /** 22:30 UTC: already the next day in Madagascar. */
    private static final Instant NOW = Instant.parse("2026-11-11T22:30:00Z");

    private static final LocalDate TODAY = LocalDate.of(2026, 11, 12);

    @Mock
    private StockMovementService stockMovementService;

    private ClosingStockCorrector sut;

    @BeforeEach
    void setUp() {
        sut = new ClosingStockCorrector(stockMovementService, Clock.fixed(NOW, ZoneOffset.UTC));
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
        verify(stockMovementService).recordAll(List.of(missing, found));
    }

    @Test
    void correct_forgottenDay_leavesTheStock() {
        // Act
        var corrected = sut.correct(TODAY.minusDays(1), List.of(correction("-2")));

        // Assert
        assertThat(corrected).isZero();
        verifyNoInteractions(stockMovementService);
    }

    private static StockMovementCommand correction(String quantity) {
        return new StockMovementCommand(
                UUID.randomUUID(),
                UUID.randomUUID(),
                StockMovementType.INVENTORY,
                new BigDecimal(quantity),
                UUID.randomUUID());
    }
}
