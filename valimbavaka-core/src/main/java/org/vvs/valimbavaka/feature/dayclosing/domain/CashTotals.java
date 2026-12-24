package org.vvs.valimbavaka.feature.dayclosing.domain;

import java.math.BigDecimal;

/**
 * Money of the day in one location.
 *
 * @param openingFloat cash left in the till by the last closing (JR-06)
 * @param received cash the sales brought in, refunds deducted
 * @param otherMethods mobile money and card payments
 * @param expenses cash the internal expenses took out of the till (DEP-01)
 * @param withdrawals cash handed over during the day (DEP-02)
 */
public record CashTotals(
        BigDecimal openingFloat,
        BigDecimal received,
        BigDecimal otherMethods,
        BigDecimal expenses,
        BigDecimal withdrawals) {

    public static final CashTotals NONE =
            new CashTotals(BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO);

    public static CashTotals ofOpeningFloat(BigDecimal amount) {
        return new CashTotals(amount, BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO);
    }

    public static CashTotals ofCash(BigDecimal amount) {
        return new CashTotals(BigDecimal.ZERO, amount, BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO);
    }

    public static CashTotals ofOtherMethods(BigDecimal amount) {
        return new CashTotals(BigDecimal.ZERO, BigDecimal.ZERO, amount, BigDecimal.ZERO, BigDecimal.ZERO);
    }

    public static CashTotals ofExpenses(BigDecimal amount) {
        return new CashTotals(BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, amount, BigDecimal.ZERO);
    }

    public static CashTotals ofWithdrawals(BigDecimal amount) {
        return new CashTotals(BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, amount);
    }

    /** Cash that should be in the till; negative when more was taken out than it held. */
    public BigDecimal expected() {
        return openingFloat.add(received).subtract(expenses).subtract(withdrawals);
    }

    public CashTotals plus(CashTotals other) {
        return new CashTotals(
                openingFloat.add(other.openingFloat),
                received.add(other.received),
                otherMethods.add(other.otherMethods),
                expenses.add(other.expenses),
                withdrawals.add(other.withdrawals));
    }
}
