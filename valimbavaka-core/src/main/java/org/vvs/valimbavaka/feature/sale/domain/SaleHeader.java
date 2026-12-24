package org.vvs.valimbavaka.feature.sale.domain;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import org.jspecify.annotations.Nullable;

/**
 * Who, where and when of a sale, checked before it is recorded.
 *
 * @param otherPayments amounts paid with other methods (VTE-05): {@code paymentMethod} takes the rest of the total
 * @param requestKey {@code Idempotency-Key} of a sale entered at the till (VTE-12), {@code null} without one
 */
public record SaleHeader(
        UUID businessDayId,
        LocalDate businessDate,
        UUID salesChannelId,
        UUID stockLocationId,
        @Nullable UUID sellerId,
        PaymentMethod paymentMethod,
        List<SalePayment> otherPayments,
        @Nullable UUID requestKey) {

    /** A sale that no request identifies: demonstration data, tests. */
    public SaleHeader(
            UUID businessDayId,
            LocalDate businessDate,
            UUID salesChannelId,
            UUID stockLocationId,
            @Nullable UUID sellerId,
            PaymentMethod paymentMethod,
            List<SalePayment> otherPayments) {
        this(
                businessDayId,
                businessDate,
                salesChannelId,
                stockLocationId,
                sellerId,
                paymentMethod,
                otherPayments,
                null);
    }

    /** A sale paid with one method. */
    public SaleHeader(
            UUID businessDayId,
            LocalDate businessDate,
            UUID salesChannelId,
            UUID stockLocationId,
            @Nullable UUID sellerId,
            PaymentMethod paymentMethod) {
        this(businessDayId, businessDate, salesChannelId, stockLocationId, sellerId, paymentMethod, List.of());
    }
}
