package org.vvs.valimbavaka.feature.invoice.dto;

import java.math.BigDecimal;

/** Amount of an invoice paid with one method (VTE-05). */
public record InvoicePaymentRDto(String paymentMethod, BigDecimal amount) {}
