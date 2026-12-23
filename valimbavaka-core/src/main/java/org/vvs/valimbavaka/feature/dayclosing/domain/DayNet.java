package org.vvs.valimbavaka.feature.dayclosing.domain;

import java.math.BigDecimal;

/**
 * What a day brought in once its expenses are paid (JR-06).
 *
 * @param sales every payment of the sales, refunds deducted
 * @param expenses every validated expense, whatever its payment method
 */
public record DayNet(BigDecimal sales, BigDecimal expenses) {

    /** Negative when the day cost more than it brought in. */
    public BigDecimal net() {
        return sales.subtract(expenses);
    }
}
