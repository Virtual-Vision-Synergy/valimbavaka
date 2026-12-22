package org.vvs.valimbavaka.feature.sale.domain;

import java.math.BigDecimal;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;

/** Part of a sale paid with one method (VTE-05); the parts of a sale add up to its total. */
@Embeddable
public record SalePayment(
        @Enumerated(EnumType.STRING) @Column(name = "payment_method", nullable = false, updatable = false, length = 20)
        PaymentMethod paymentMethod,

        @Column(name = "amount", nullable = false, updatable = false, precision = 19, scale = 2)
        BigDecimal amount) {}
