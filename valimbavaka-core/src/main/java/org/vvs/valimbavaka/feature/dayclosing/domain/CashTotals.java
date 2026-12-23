package org.vvs.valimbavaka.feature.dayclosing.domain;

import java.math.BigDecimal;

/**
 * Money of the day in one location.
 *
 * @param openingFloat change left in the till by the last closing (JR-06)
 * @param received cash the sales brought in, refunds deducted
 * @param otherMethods mobile money and card payments
 * @param expenses cash the internal expenses took out of the till (DEP-01)
 */
public record CashTotals(BigDecimal openingFloat, BigDecimal received, BigDecimal otherMethods, BigDecimal expenses) {

    public static final CashTotals NONE =
            new CashTotals(BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO);

    public static CashTotals ofOpeningFloat(BigDecimal amount) {
        return new CashTotals(amount, BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO);
    }

    public static CashTotals ofCash(BigDecimal amount) {
        return new CashTotals(BigDecimal.ZERO, amount, BigDecimal.ZERO, BigDecimal.ZERO);
    }

    public static CashTotals ofOtherMethods(BigDecimal amount) {
        return new CashTotals(BigDecimal.ZERO, BigDecimal.ZERO, amount, BigDecimal.ZERO);
    }

    public static CashTotals ofExpenses(BigDecimal amount) {
        return new CashTotals(BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, amount);
    }

    /** Cash that should be in the till; negative when the refunds and the expenses exceed the float and the sales. */
    public BigDecimal expected() {
        return openingFloat.add(received).subtract(expenses);
    }

    public CashTotals plus(CashTotals other) {
        return new CashTotals(
                openingFloat.add(other.openingFloat),
                received.add(other.received),
                otherMethods.add(other.otherMethods),
                expenses.add(other.expenses));
    }
}
