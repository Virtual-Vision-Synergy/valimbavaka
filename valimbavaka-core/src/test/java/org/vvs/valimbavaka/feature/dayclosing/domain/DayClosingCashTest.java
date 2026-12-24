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
    void count_floatKept_leavesTheRestToHandOverAndEverythingToTheNextDay() {
        // Act
        keep("550", "50");

        // Assert
        assertThat(sut.getFloatLeftAmount()).isEqualByComparingTo("50");
        assertThat(sut.getToHandOverAmount()).isEqualByComparingTo("500");
        assertThat(sut.leftForTheNextDay()).isEqualByComparingTo("550");
    }

    @Test
    void count_anotherFloatOnly_isAChange() {
        // Arrange
        keep("550", "50");

        // Act + Assert
        assertThat(keep("550", "50")).isFalse();
        assertThat(keep("550", "60")).isTrue();
        assertThat(sut.getToHandOverAmount()).isEqualByComparingTo("490");
    }

    @Test
    void settle_cashHandedOverAfterTheCount_leavesTheCountedCashWithoutGap() {
        // Arrange
        keep("550", "50");
        var totals = TOTALS.plus(CashTotals.ofWithdrawals(new BigDecimal("500")));

        // Act
        sut.settle(totals);
        sut.settle(totals);

        // Assert
        assertThat(sut.getCountedAmount()).isEqualByComparingTo("50");
        assertThat(sut.getFloatLeftAmount()).isEqualByComparingTo("50");
        assertThat(sut.getToHandOverAmount()).isEqualByComparingTo("0");
        assertThat(sut.status(totals)).isEqualTo(ClosingCountStatus.MATCHED);
    }

    @Test
    void settle_moreHandedOverThanPlanned_takesTheRestFromTheFloat() {
        // Arrange
        keep("550", "50");

        // Act
        sut.settle(TOTALS.plus(CashTotals.ofWithdrawals(new BigDecimal("520"))));

        // Assert
        assertThat(sut.getFloatLeftAmount()).isEqualByComparingTo("30");
        assertThat(sut.getToHandOverAmount()).isEqualByComparingTo("0");
    }

    @Test
    void settle_gapExplained_keepsTheGapAndItsExplanation() {
        // Arrange
        count("545", "monnaie rendue en trop");
        var totals = TOTALS.plus(CashTotals.ofWithdrawals(new BigDecimal("100")));

        // Act
        sut.settle(totals);

        // Assert
        assertThat(sut.getCountedAmount()).isEqualByComparingTo("445");
        assertThat(sut.status(totals)).isEqualTo(ClosingCountStatus.EXPLAINED);
    }

    @Test
    void settle_countAlreadyShortOfTheCashHandedOver_asksForANewCount() {
        // Arrange
        count("250", "le chef a pris 300");
        var totals = TOTALS.plus(CashTotals.ofWithdrawals(new BigDecimal("300")));

        // Act
        sut.settle(totals);

        // Assert
        assertThat(sut.getCountedAmount()).isEqualByComparingTo("250");
        assertThat(sut.status(totals)).isEqualTo(ClosingCountStatus.MOVED);
    }

    @Test
    void settle_saleAfterTheCount_asksForANewCount() {
        // Arrange
        count("550", null);
        var totals = TOTALS.plus(CashTotals.ofWithdrawals(BigDecimal.TEN)).plus(CashTotals.ofCash(BigDecimal.ONE));

        // Act
        sut.settle(totals);

        // Assert
        assertThat(sut.getCountedAmount()).isEqualByComparingTo("550");
        assertThat(sut.status(totals)).isEqualTo(ClosingCountStatus.MOVED);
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

    private boolean keep(String amount, String floatLeft) {
        var author = new CountAuthor(HANTA, false);
        return sut.count(new CashCount(new BigDecimal(amount), new BigDecimal(floatLeft), null, FIRST, author), TOTALS);
    }

    private void count(String amount, String note) {
        sut.count(new CashCount(new BigDecimal(amount), note, FIRST, new CountAuthor(HANTA, false)), TOTALS);
    }
}
