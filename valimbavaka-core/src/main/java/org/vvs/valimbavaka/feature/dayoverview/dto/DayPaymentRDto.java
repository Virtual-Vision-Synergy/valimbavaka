package org.vvs.valimbavaka.feature.dayoverview.dto;

import java.math.BigDecimal;

import org.jspecify.annotations.Nullable;

import org.vvs.valimbavaka.feature.sale.domain.PaymentMethod;

/**
 * Money of one payment method over a business day (VTE-13), in ariary. The amounts are {@code null} while they must
 * stay hidden.
 *
 * @param salesCount sales of the day paid with it, even partly
 * @param sold what they brought in
 * @param refunded what was given back that day on earlier sales, positive
 * @param services what the salon services brought in, zero when the sales are filtered
 * @param net {@code sold + services - refunded}, as in the closing
 */
public record DayPaymentRDto(
        PaymentMethod paymentMethod,
        long salesCount,
        @Nullable BigDecimal sold,
        @Nullable BigDecimal refunded,
        @Nullable BigDecimal services,
        @Nullable BigDecimal net) {

    /** The same line without its amounts. */
    public DayPaymentRDto masked() {
        return new DayPaymentRDto(paymentMethod, salesCount, null, null, null, null);
    }
}
