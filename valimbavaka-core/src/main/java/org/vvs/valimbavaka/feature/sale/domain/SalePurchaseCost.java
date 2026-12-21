package org.vvs.valimbavaka.feature.sale.domain;

import java.math.BigDecimal;

/**
 * Purchase cost of the goods of a sale (margin, COM-02).
 *
 * @param amount sum of quantity × unit cost, 2 decimals; a line whose cost is unknown counts for its net total, so that
 *         it brings no margin
 * @param incomplete at least one line has no known purchase cost
 */
public record SalePurchaseCost(BigDecimal amount, boolean incomplete) {}
