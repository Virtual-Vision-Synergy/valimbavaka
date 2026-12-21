package org.vvs.valimbavaka.feature.sale.dto;

import java.math.BigDecimal;
import java.util.UUID;

import org.vvs.valimbavaka.feature.sale.domain.PaymentMethod;

/** Net amount of the sales of one stock location paid with one method over a business day (closing cash, JR-06). */
public record SalePaymentTotalRDto(UUID stockLocationId, PaymentMethod paymentMethod, BigDecimal amount) {}
