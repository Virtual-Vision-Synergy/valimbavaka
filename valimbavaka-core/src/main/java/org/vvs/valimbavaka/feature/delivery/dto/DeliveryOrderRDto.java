package org.vvs.valimbavaka.feature.delivery.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import org.jspecify.annotations.Nullable;

import org.vvs.valimbavaka.feature.delivery.domain.DeliveryFailureReason;
import org.vvs.valimbavaka.feature.delivery.domain.DeliveryPayment;
import org.vvs.valimbavaka.feature.delivery.domain.DeliveryStatus;

/**
 * Order to deliver. {@code saleCancelled}: the sale of the delivered order was cancelled or credited afterwards (JR-10).
 * {@code scheduledDate} + {@code driverId} identify the round, {@code stopNumber} the position in
 * it; {@code amount} is the amount to collect, once {@code discountAmount} of the promotion is taken off;
 * {@code createdBy} is the seller who entered the order. A failed order carries its {@code failureReason}, the driver's
 * {@code failureNote} and the stock return {@code returnTransferId}.
 * A delivered or failed order can be undone (LIV-05) for a limited time after {@code updatedAt}, back to
 * {@code previousStatus}. {@code paymentMethod} is what the driver said at the door (LIV-09), null if he did not say;
 * {@code cancellationReason} is set on a cancelled order.
 */
public record DeliveryOrderRDto(
        UUID id,
        String number,
        DeliveryStatus status,
        String customerName,
        String customerPhone,
        String address,
        @Nullable String district,
        UUID driverId,
        LocalDate scheduledDate,
        int stopNumber,
        BigDecimal amount,
        BigDecimal discountAmount,
        @Nullable UUID promotionId,
        @Nullable String note,
        @Nullable DeliveryFailureReason failureReason,
        @Nullable String failureNote,
        @Nullable UUID returnTransferId,
        @Nullable DeliveryPayment paymentMethod,
        @Nullable String cancellationReason,
        List<DeliveryOrderLineRDto> lines,
        Instant createdAt,
        @Nullable UUID createdBy,
        @Nullable UUID saleId,
        boolean saleCancelled,
        @Nullable DeliveryStatus previousStatus,
        Instant updatedAt,
        long version) {}
