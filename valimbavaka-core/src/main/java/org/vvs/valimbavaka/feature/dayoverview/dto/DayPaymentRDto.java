package org.vvs.valimbavaka.feature.dayoverview.dto;

import java.math.BigDecimal;

import org.vvs.valimbavaka.feature.sale.domain.PaymentMethod;

/**
 * Money of one payment method over a business day (VTE-13), in ariary.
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
        BigDecimal sold,
        BigDecimal refunded,
        BigDecimal services,
        BigDecimal net) {}
