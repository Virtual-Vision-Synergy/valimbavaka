package org.vvs.valimbavaka.feature.sale.domain;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import org.jspecify.annotations.Nullable;

/**
 * A sale requested by the counter (VTE-01) or by another feature (an order delivered, LIV-03).
 *
 * @param salesChannelId active sales channel of the referential (SYS-05); it decides the stock location
 * @param sellerId active account with the seller role, credited with the sale (commission COM-02); {@code null} only
 *     from another feature when nobody is to be credited (order entered by the administrator, LIV-03), never from
 *     the counter
 * @param lines 1 to 100 lines, each article once
 * @param promoCode promo code typed by the customer at the counter (VTE-04), {@code null} if none; the server checks
 *     it and decides the discount
 * @param agreedDiscount discount agreed beforehand by another feature (an order delivered, LIV-03), applied as is;
 *     {@code null} at the counter, where the server decides it from the promotions of the day
 * @param specialDiscount amount in ariary the administrator takes off by hand (VTE-14), on top of the promotion and of
 *     what is offered; {@code null} if none
 * @param otherPayments amounts paid with other methods (VTE-05), empty if {@code paymentMethod} pays everything;
 *     otherwise it takes the rest of the total
 * @param replay how the sale was concluded during a network cut (VTE-18), {@code null} for a sale made now
 */
public record SaleCommand(
        UUID salesChannelId,
        @Nullable UUID sellerId,
        PaymentMethod paymentMethod,
        List<SaleLineCommand> lines,
        @Nullable String promoCode,
        @Nullable SaleDiscount agreedDiscount,
        @Nullable BigDecimal specialDiscount,
        List<SalePayment> otherPayments,
        @Nullable SaleReplay replay) {

    /** A sale without special discount. */
    public SaleCommand(
            UUID salesChannelId,
            @Nullable UUID sellerId,
            PaymentMethod paymentMethod,
            List<SaleLineCommand> lines,
            @Nullable String promoCode,
            @Nullable SaleDiscount agreedDiscount,
            List<SalePayment> otherPayments) {
        this(salesChannelId, sellerId, paymentMethod, lines, promoCode, agreedDiscount, null, otherPayments, null);
    }

    /** A sale without promo code (another feature, or a customer who gave none). */
    public SaleCommand(
            UUID salesChannelId, @Nullable UUID sellerId, PaymentMethod paymentMethod, List<SaleLineCommand> lines) {
        this(salesChannelId, sellerId, paymentMethod, lines, null, null, List.of());
    }

    /** A sale of the counter, with the promo code typed by the customer if any. */
    public SaleCommand(
            UUID salesChannelId,
            @Nullable UUID sellerId,
            PaymentMethod paymentMethod,
            List<SaleLineCommand> lines,
            @Nullable String promoCode) {
        this(salesChannelId, sellerId, paymentMethod, lines, promoCode, null, List.of());
    }

    /** A sale whose discount was agreed beforehand (an order delivered, LIV-03). */
    public SaleCommand(
            UUID salesChannelId,
            @Nullable UUID sellerId,
            PaymentMethod paymentMethod,
            List<SaleLineCommand> lines,
            SaleDiscount agreedDiscount) {
        this(salesChannelId, sellerId, paymentMethod, lines, null, agreedDiscount, List.of());
    }
}
