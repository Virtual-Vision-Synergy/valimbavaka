package org.vvs.valimbavaka.feature.sale.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import org.jspecify.annotations.Nullable;

import org.vvs.valimbavaka.feature.sale.domain.PaymentMethod;
import org.vvs.valimbavaka.shared.operation.OperationStatus;

/**
 * Recorded sale; {@code promotionId} is the promotion that gave {@code discountAmount} (PRO-02); {@code createdAt} is
 * the time of the sale and {@code createdBy} the account that entered it; {@code specialDiscountAmount} is the part of the
 * discount granted by the administrator (VTE-14).
 */
public record SaleRDto(
        UUID id,
        String number,
        UUID businessDayId,
        LocalDate businessDate,
        UUID salesChannelId,
        UUID stockLocationId,
        @Nullable UUID sellerId,
        PaymentMethod paymentMethod,
        List<SalePaymentRDto> payments,
        OperationStatus status,
        BigDecimal subtotal,
        BigDecimal discountAmount,
        BigDecimal specialDiscountAmount,
        @Nullable UUID promotionId,
        BigDecimal total,
        List<SaleLineRDto> lines,
        Instant createdAt,
        @Nullable UUID createdBy) {}
