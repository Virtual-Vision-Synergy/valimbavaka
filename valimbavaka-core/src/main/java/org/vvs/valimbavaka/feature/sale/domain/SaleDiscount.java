package org.vvs.valimbavaka.feature.sale.domain;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.jspecify.annotations.Nullable;

/**
 * Discount decided by the server for a sale (PRO-02), value of the offered articles included (VTE-10).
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

    /**
     * This discount plus the value of what is offered on the lines (VTE-10). Each line keeps its own part of the
     * promotion; without any gift, nothing changes.
     */
    public SaleDiscount plusOffered(List<PricedSaleLine> lines) {
        var given = lines.stream().map(PricedSaleLine::offeredAmount).reduce(BigDecimal.ZERO, BigDecimal::add);
        if (given.signum() == 0) {
            return this;
        }
        var weights = lines.stream()
                .map(line ->
                        shares.isEmpty() ? line.paidAmount() : shares.getOrDefault(line.articleId(), BigDecimal.ZERO))
                .toList();
        var parts = DiscountAllocation.split(amount, weights);
        var combined = new HashMap<UUID, BigDecimal>();
        for (int i = 0; i < parts.size(); i++) {
            var line = lines.get(i);
            combined.put(line.articleId(), parts.get(i).add(line.offeredAmount()));
        }
        return new SaleDiscount(amount.signum() > 0 ? promotionId : null, amount.add(given), combined);
    }
}
