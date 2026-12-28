package org.vvs.valimbavaka.feature.sale.domain;

import java.math.BigDecimal;
import java.time.Instant;

import org.jspecify.annotations.Nullable;

/**
 * How a sale made during a network cut was concluded at the till, before the server knew it (VTE-18): the customer has
 * already paid and left.
 *
 * @param enteredAt when the sale was entered; its promotions are those of that moment
 * @param displayedTotal amount the till displayed, only compared with the total of the server; {@code null} if unknown
 */
public record SaleReplay(Instant enteredAt, @Nullable BigDecimal displayedTotal) {}
