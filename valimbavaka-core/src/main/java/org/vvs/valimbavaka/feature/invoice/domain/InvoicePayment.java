package org.vvs.valimbavaka.feature.invoice.domain;

import java.math.BigDecimal;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

/**
 * Amount paid with one method, printed on the invoice (VTE-05), frozen when it is issued. The method is kept as text,
 * like {@link InvoiceDraft#paymentMethod()}.
 */
@Embeddable
public record InvoicePayment(
        @Column(name = "payment_method", nullable = false, updatable = false, length = 20)
        String paymentMethod,

        @Column(name = "amount", nullable = false, updatable = false, precision = 19, scale = 2)
        BigDecimal amount) {}
