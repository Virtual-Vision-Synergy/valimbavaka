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

    private static final CashTotals TOTALS = new CashTotals(
            new BigDecimal("50"),
            new BigDecimal("630"),
            new BigDecimal("200"),
            new BigDecimal("100"),
            new BigDecimal("30"));

    private final DayClosingCash sut = DayClosingCash.create(UUID.randomUUID(), UUID.randomUUID(), TOTALS);

    @Test
    void create_notCounted_hasNoCountedAmount() {
        assertThat(sut.getExpectedAmount()).isEqualByComparingTo("550");
        assertThat(sut.getOtherMethodsAmount()).isEqualByComparingTo("200");
        assertThat(sut.getExpensesAmount()).isEqualByComparingTo("100");
        assertThat(sut.getWithdrawalsAmount()).isEqualByComparingTo("30");
        assertThat(sut.totals().received()).isEqualByComparingTo("630");
        assertThat(sut.getCountedAmount()).isNull();
        assertThat(sut.getCountedAt()).isNull();
        assertThat(sut.getCountedBy()).isNull();
    }

    @Test
    void count_newAmount_replacesTheAmountItsAuthorAndItsTime() {
        // Arrange
        sut.count(new CashCount(new BigDecimal("450"), FIRST, HANTA), TOTALS);

        // Act
        var changed = sut.count(new CashCount(BigDecimal.ZERO, SECOND, RANDY), TOTALS);

        // Assert
        assertThat(changed).isTrue();
        assertThat(sut.getCountedAmount()).isEqualByComparingTo("0");
        assertThat(sut.getCountedAt()).isEqualTo(SECOND);
        assertThat(sut.getCountedBy()).isEqualTo(RANDY);
    }

    @Test
    void count_sameAmountWithAnotherScale_changesNothing() {
        // Arrange
        sut.count(new CashCount(new BigDecimal("450"), FIRST, HANTA), TOTALS);

        // Act
        var changed = sut.count(new CashCount(new BigDecimal("450.00"), SECOND, RANDY), TOTALS);

        // Assert
        assertThat(changed).isFalse();
        assertThat(sut.getCountedBy()).isEqualTo(HANTA);
    }

    @Test
    void count_anyAmount_staysInTheTillForTheNextDay() {
        // Act
        sut.count(new CashCount(new BigDecimal("450"), FIRST, HANTA), TOTALS);

        // Assert
        assertThat(sut.getFloatLeftAmount()).isEqualByComparingTo("450");
    }

    @Test
    void totals_savedLine_returnsTheAmountsItWasFrozenWith() {
        // Act
        var totals = sut.totals();

        // Assert
        assertThat(totals.openingFloat()).isEqualByComparingTo("50");
        assertThat(totals.received()).isEqualByComparingTo("630");
        assertThat(totals.expenses()).isEqualByComparingTo("100");
        assertThat(totals.withdrawals()).isEqualByComparingTo("30");
        assertThat(totals.expected()).isEqualByComparingTo("550");
    }

    @Test
    void count_gapThenItsExplanation_keepsTheExplanation() {
        // Arrange
        count("500", null);
        assertThat(sut.status(TOTALS)).isEqualTo(ClosingCountStatus.UNEXPLAINED);

        // Act
        count("500", "monnaie rendue en trop");

        // Assert
        assertThat(sut.status(TOTALS)).isEqualTo(ClosingCountStatus.EXPLAINED);
        assertThat(sut.getNote()).isEqualTo("monnaie rendue en trop");
    }

    @Test
    void count_withoutGap_dropsTheExplanationSent() {
        // Act
        count("550", "je ne sais pas");

        // Assert
        assertThat(sut.status(TOTALS)).isEqualTo(ClosingCountStatus.MATCHED);
        assertThat(sut.getNote()).isNull();
    }

    @Test
    void status_saleAfterTheCount_isMoved() {
        // Arrange
        count("550", null);

        // Act
        var status = sut.status(TOTALS.plus(CashTotals.ofCash(BigDecimal.TEN)));

        // Assert
        assertThat(status).isEqualTo(ClosingCountStatus.MOVED);
    }

    private void count(String amount, String note) {
        sut.count(new CashCount(new BigDecimal(amount), note, FIRST, new CountAuthor(HANTA, false)), TOTALS);
    }
}
