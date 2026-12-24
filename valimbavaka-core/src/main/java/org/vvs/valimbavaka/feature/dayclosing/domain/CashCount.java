package org.vvs.valimbavaka.feature.dayclosing.domain;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

import org.jspecify.annotations.Nullable;

/**
 * Cash counted in the till of a location: how much, how much of it stays there for the next day ({@code null} when it
 * was not said), why it has a gap, when
 * and by whom.
 */
public record CashCount(
        BigDecimal amount,
        @Nullable BigDecimal floatLeft,
        @Nullable String note,
        Instant at,
        CountAuthor author) {

    /** Count of a user who sees the expected cash, without explanation. */
    public CashCount(BigDecimal amount, @Nullable BigDecimal floatLeft, Instant at, @Nullable UUID by) {
        this(amount, floatLeft, null, at, new CountAuthor(by, false));
    }
}
