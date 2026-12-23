package org.vvs.valimbavaka.feature.dayclosing.domain;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

import org.junit.jupiter.api.Test;

class DayClosingCashTest {

    private static final Instant FIRST = Instant.parse("2026-12-21T15:00:00Z");
    private static final Instant SECOND = Instant.parse("2026-12-21T16:00:00Z");
    private static final UUID HANTA = UUID.randomUUID();
    private static final UUID RANDY = UUID.randomUUID();

    private final DayClosingCash sut = DayClosingCash.create(
            UUID.randomUUID(),
            UUID.randomUUID(),
            new CashTotals(new BigDecimal("600"), new BigDecimal("200"), new BigDecimal("100")));

    @Test
    void create_notCounted_hasNoCountedAmount() {
        assertThat(sut.getExpectedAmount()).isEqualByComparingTo("500");
        assertThat(sut.getOtherMethodsAmount()).isEqualByComparingTo("200");
        assertThat(sut.getExpensesAmount()).isEqualByComparingTo("100");
        assertThat(sut.getCountedAmount()).isNull();
        assertThat(sut.getCountedAt()).isNull();
        assertThat(sut.getCountedBy()).isNull();
    }

    @Test
    void count_newAmount_replacesTheAmountItsAuthorAndItsTime() {
        // Arrange
        sut.count(new CashCount(new BigDecimal("450"), FIRST, HANTA));

        // Act
        var changed = sut.count(new CashCount(BigDecimal.ZERO, SECOND, RANDY));

        // Assert
        assertThat(changed).isTrue();
        assertThat(sut.getCountedAmount()).isEqualByComparingTo("0");
        assertThat(sut.getCountedAt()).isEqualTo(SECOND);
        assertThat(sut.getCountedBy()).isEqualTo(RANDY);
    }

    @Test
    void count_sameAmountWithAnotherScale_changesNothing() {
        // Arrange
        sut.count(new CashCount(new BigDecimal("450"), FIRST, HANTA));

        // Act
        var changed = sut.count(new CashCount(new BigDecimal("450.00"), SECOND, RANDY));

        // Assert
        assertThat(changed).isFalse();
        assertThat(sut.getCountedBy()).isEqualTo(HANTA);
    }

    @Test
    void totals_savedLine_returnsTheAmountsItWasFrozenWith() {
        // Act
        var totals = sut.totals();

        // Assert
        assertThat(totals.received()).isEqualByComparingTo("600");
        assertThat(totals.expenses()).isEqualByComparingTo("100");
        assertThat(totals.expected()).isEqualByComparingTo("500");
    }
}
