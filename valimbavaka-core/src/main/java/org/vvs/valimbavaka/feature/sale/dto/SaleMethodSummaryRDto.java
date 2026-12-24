package org.vvs.valimbavaka.feature.sale.dto;

import java.math.BigDecimal;

import org.vvs.valimbavaka.feature.sale.domain.PaymentMethod;

/**
 * One payment method over a business day (VTE-13).
 *
 * @param salesCount sales of the day paid with it; a shared payment counts once for each of its methods
 * @param sold what these sales brought in with it, discount deducted
 * @param refunded what the credit notes of the day gave back on earlier sales paid with it, positive
 */
public record SaleMethodSummaryRDto(
        PaymentMethod paymentMethod, long salesCount, BigDecimal sold, BigDecimal refunded) {}
