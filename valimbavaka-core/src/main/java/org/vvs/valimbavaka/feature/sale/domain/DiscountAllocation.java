package org.vvs.valimbavaka.feature.sale.domain;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;

/**
 * Splits the discount of a sale between its lines in proportion to a weight per line, on 2 decimals. The running sum
 * is rounded rather than each part, so the parts always add up exactly to the discount.
 */
final class DiscountAllocation {

    private DiscountAllocation() {}

    /**
     * Part of {@code discount} of each line, in the order of {@code weights}; zero everywhere without discount or
     * weight.
     */
    static List<BigDecimal> split(BigDecimal discount, List<BigDecimal> weights) {
        var totalWeight = weights.stream().reduce(BigDecimal.ZERO, BigDecimal::add);
        var parts = new ArrayList<BigDecimal>();
        var running = BigDecimal.ZERO;
        var allocated = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        for (var weight : weights) {
            running = running.add(weight);
            var target = totalWeight.signum() == 0
                    ? allocated
                    : discount.multiply(running).divide(totalWeight, 2, RoundingMode.HALF_UP);
            parts.add(target.subtract(allocated));
            allocated = target;
        }
        return parts;
    }
}
