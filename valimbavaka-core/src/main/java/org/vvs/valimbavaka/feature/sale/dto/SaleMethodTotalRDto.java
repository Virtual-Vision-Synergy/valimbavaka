package org.vvs.valimbavaka.feature.sale.dto;

import java.math.BigDecimal;

import org.vvs.valimbavaka.feature.sale.domain.PaymentMethod;

/** Number of sales paid, even partly, with one method, and the amount paid with it (VTE-13). */
public record SaleMethodTotalRDto(PaymentMethod paymentMethod, long count, BigDecimal amount) {}
