package org.vvs.valimbavaka.feature.dayclosing.domain;

import java.math.BigDecimal;

/** What the sales of the day brought in one location: the cash expected in the till and the other payment methods. */
public record CashTotals(BigDecimal expected, BigDecimal otherMethods) {

    public static final CashTotals NONE = new CashTotals(BigDecimal.ZERO, BigDecimal.ZERO);

    public CashTotals plus(CashTotals other) {
        return new CashTotals(expected.add(other.expected), otherMethods.add(other.otherMethods));
    }
}
