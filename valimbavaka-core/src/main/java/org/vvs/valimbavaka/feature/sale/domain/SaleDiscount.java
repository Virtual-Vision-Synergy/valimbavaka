package org.vvs.valimbavaka.feature.sale.domain;

import java.math.BigDecimal;
import java.util.Map;
import java.util.UUID;

import org.jspecify.annotations.Nullable;

/**
 * Discount decided by the server for a sale (PRO-02).
 *
 * @param promotionId promotion that gives the discount, {@code null} when there is none
 * @param amount discount in ariary, 2 decimals, never above the subtotal (the sale caps it)
 * @param shares weight of each covered article in the discount (article id → ariary); empty = every line by amount
 */
public record SaleDiscount(@Nullable UUID promotionId, BigDecimal amount, Map<UUID, BigDecimal> shares) {

    /** No discount: the total equals the subtotal. */
    public static final SaleDiscount NONE = new SaleDiscount(null, new BigDecimal("0.00"));

    public SaleDiscount {
        shares = Map.copyOf(shares);
    }

    /** Discount of the whole sale, spread over every line by amount. */
    public SaleDiscount(@Nullable UUID promotionId, BigDecimal amount) {
        this(promotionId, amount, Map.of());
    }
}
