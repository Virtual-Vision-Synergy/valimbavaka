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

    private static final CashTotals TOTALS =
            new CashTotals(new BigDecimal("50"), new BigDecimal("600"), new BigDecimal("200"), new BigDecimal("100"));

    private final DayClosingCash sut = DayClosingCash.create(UUID.randomUUID(), UUID.randomUUID(), TOTALS);

    @Test
    void create_notCounted_hasNoCountedAmount() {
        assertThat(sut.getExpectedAmount()).isEqualByComparingTo("550");
        assertThat(sut.getOtherMethodsAmount()).isEqualByComparingTo("200");
        assertThat(sut.getExpensesAmount()).isEqualByComparingTo("100");
        assertThat(sut.getCountedAmount()).isNull();
        assertThat(sut.getCountedAt()).isNull();
        assertThat(sut.getCountedBy()).isNull();
    }

    @Test
    void count_newAmount_replacesTheAmountItsAuthorAndItsTime() {
        // Arrange
        sut.count(new CashCount(new BigDecimal("450"), null, FIRST, HANTA), TOTALS);

        // Act
        var changed = sut.count(new CashCount(BigDecimal.ZERO, null, SECOND, RANDY), TOTALS);

        // Assert
        assertThat(changed).isTrue();
        assertThat(sut.getCountedAmount()).isEqualByComparingTo("0");
        assertThat(sut.getCountedAt()).isEqualTo(SECOND);
        assertThat(sut.getCountedBy()).isEqualTo(RANDY);
    }

    @Test
    void count_sameAmountWithAnotherScale_changesNothing() {
        // Arrange
        sut.count(new CashCount(new BigDecimal("450"), null, FIRST, HANTA), TOTALS);

        // Act
        var changed = sut.count(new CashCount(new BigDecimal("450.00"), null, SECOND, RANDY), TOTALS);

        // Assert
        assertThat(changed).isFalse();
        assertThat(sut.getCountedBy()).isEqualTo(HANTA);
    }

    @Test
    void count_sameAmountWithAnotherFloat_replacesTheFloat() {
        // Arrange
        sut.count(new CashCount(new BigDecimal("450"), null, FIRST, HANTA), TOTALS);

        // Act
        var changed = sut.count(new CashCount(new BigDecimal("450"), new BigDecimal("40"), SECOND, RANDY), TOTALS);

        // Assert
        assertThat(changed).isTrue();
        assertThat(sut.getFloatLeftAmount()).isEqualByComparingTo("40");
    }

    @Test
    void totals_savedLine_returnsTheAmountsItWasFrozenWith() {
        // Act
        var totals = sut.totals();

        // Assert
        assertThat(totals.openingFloat()).isEqualByComparingTo("50");
        assertThat(totals.received()).isEqualByComparingTo("600");
        assertThat(totals.expenses()).isEqualByComparingTo("100");
        assertThat(totals.expected()).isEqualByComparingTo("550");
    }

    @Test
    void count_blindGap_isShownAfterTheSecondCountThenExplained() {
        // Act + Assert: the first count hides the gap and drops the explanation
        blind("500", "je ne sais pas");
        assertThat(sut.status(TOTALS)).isEqualTo(ClosingCountStatus.RECOUNT);
        assertThat(sut.getNote()).isNull();

        // The same amount counted again confirms it
        blind("500", null);
        assertThat(sut.status(TOTALS)).isEqualTo(ClosingCountStatus.UNEXPLAINED);
        assertThat(sut.getSeenGap()).isEqualByComparingTo("-50");

        blind("500", "monnaie rendue en trop");
        assertThat(sut.status(TOTALS)).isEqualTo(ClosingCountStatus.EXPLAINED);
    }

    @Test
    void count_amountChangedAfterTheGapWasShown_keepsTheGapThatWasShown() {
        // Arrange
        blind("500", null);
        blind("500", null);

        // Act
        blind("550", null);

        // Assert
        assertThat(sut.status(TOTALS)).isEqualTo(ClosingCountStatus.MATCHED);
        assertThat(sut.getSeenGap()).isEqualByComparingTo("-50");
    }

    @Test
    void status_saleAfterTheCount_isMoved() {
        // Arrange
        blind("550", null);

        // Act
        var status = sut.status(TOTALS.plus(CashTotals.ofCash(BigDecimal.TEN)));

        // Assert
        assertThat(status).isEqualTo(ClosingCountStatus.MOVED);
    }

    private void blind(String amount, String note) {
        sut.count(new CashCount(new BigDecimal(amount), null, note, FIRST, new CountAuthor(HANTA, true)), TOTALS);
    }
}
