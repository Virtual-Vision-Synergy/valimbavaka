package org.vvs.valimbavaka.feature.sale.domain;

import java.time.LocalDate;
import java.util.UUID;

import org.jspecify.annotations.Nullable;

/**
 * Filters of the day's sales list (VTE-07): one business day, optionally one channel, one seller and one payment
 * method, whole or part of the payment (VTE-13); a {@code null}
 * criterion means "all" (a {@code null} day is resolved to today by the service).
 */
public record SaleFilter(
        @Nullable LocalDate businessDate,
        @Nullable UUID salesChannelId,
        @Nullable UUID sellerId,
        @Nullable PaymentMethod paymentMethod) {

    /** Every payment method. */
    public SaleFilter(@Nullable LocalDate businessDate, @Nullable UUID salesChannelId, @Nullable UUID sellerId) {
        this(businessDate, salesChannelId, sellerId, null);
    }
}
