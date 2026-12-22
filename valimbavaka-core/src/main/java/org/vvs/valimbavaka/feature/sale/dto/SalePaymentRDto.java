package org.vvs.valimbavaka.feature.sale.dto;

import java.math.BigDecimal;

import org.vvs.valimbavaka.feature.sale.domain.PaymentMethod;

/** Amount of a sale paid with one method (VTE-05). */
public record SalePaymentRDto(PaymentMethod paymentMethod, BigDecimal amount) {}
