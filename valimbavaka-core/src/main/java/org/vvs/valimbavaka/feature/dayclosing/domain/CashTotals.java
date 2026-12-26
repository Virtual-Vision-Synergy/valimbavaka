package org.vvs.valimbavaka.feature.dayclosing.domain;

import java.math.BigDecimal;

/**
 * Money of the day in one location.
 *
 * @param openingFloat cash left in the till by the last closing (JR-06)
 * @param received cash the sales brought in, refunds deducted
 * @param otherMethods mobile money and card payments
 * @param expenses cash the internal expenses took out of the till (DEP-01)
 * @param withdrawals cash handed over during the day (DEP-02), minus the prepared cash put back that day (DEP-04)
 * @param prepared cash the closing puts aside for the owner (DEP-04), counted first: it is not off the expected cash
 */
public record CashTotals(
        BigDecimal openingFloat,
        BigDecimal received,
        BigDecimal otherMethods,
        BigDecimal expenses,
        BigDecimal withdrawals,
        BigDecimal prepared) {

    public static final CashTotals NONE =
            new CashTotals(BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO);

    /** Money of a day whose closing prepared nothing. */
    public CashTotals(
            BigDecimal openingFloat,
            BigDecimal received,
            BigDecimal otherMethods,
            BigDecimal expenses,
            BigDecimal withdrawals) {
        this(openingFloat, received, otherMethods, expenses, withdrawals, BigDecimal.ZERO);
    }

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

    public static CashTotals ofPrepared(BigDecimal amount) {
        return new CashTotals(
                BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, amount);
    }

    /** Cash to count in the evening, prepared cash included; negative when more was taken out than the till held. */
    public BigDecimal expected() {
        return openingFloat.add(received).subtract(expenses).subtract(withdrawals);
    }

    public CashTotals plus(CashTotals other) {
        return new CashTotals(
                openingFloat.add(other.openingFloat),
                received.add(other.received),
                otherMethods.add(other.otherMethods),
                expenses.add(other.expenses),
                withdrawals.add(other.withdrawals),
                prepared.add(other.prepared));
    }
}
