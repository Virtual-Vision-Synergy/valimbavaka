package org.vvs.valimbavaka.feature.delivery.domain;

import java.math.BigDecimal;
import java.util.Map;
import java.util.UUID;

import org.jspecify.annotations.Nullable;

/**
 * Discount of the automatic promotion agreed when an order is entered (LIV-01, PRO-02).
 *
 * @param promotionId promotion that gives the discount, {@code null} when there is none
 * @param amount discount in ariary, never above the price of the articles (the order caps it)
 * @param shares part of the discount of each covered article (article id → ariary)
 */
public record DeliveryDiscount(@Nullable UUID promotionId, BigDecimal amount, Map<UUID, BigDecimal> shares) {

    /** No promotion applies: the customer pays the price of the articles. */
    public static final DeliveryDiscount NONE = new DeliveryDiscount(null, new BigDecimal("0.00"), Map.of());

    public DeliveryDiscount {
        shares = Map.copyOf(shares);
    }
}
