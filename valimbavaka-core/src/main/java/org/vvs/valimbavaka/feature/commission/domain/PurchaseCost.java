package org.vvs.valimbavaka.feature.commission.domain;

import java.math.BigDecimal;

/**
 * Purchase cost of an operation, deducted from its revenue by a margin rule.
 *
 * @param incomplete at least one article sold has no known cost: it brings no margin and the commission says so
 */
public record PurchaseCost(BigDecimal amount, boolean incomplete) {}
