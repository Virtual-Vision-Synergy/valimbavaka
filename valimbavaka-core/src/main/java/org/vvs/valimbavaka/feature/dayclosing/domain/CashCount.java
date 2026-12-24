package org.vvs.valimbavaka.feature.dayclosing.domain;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

import org.jspecify.annotations.Nullable;

/**
 * Cash counted in the till of a location: how much, why it has a gap, when and by whom.
 *
 * @param floatLeft part of the amount kept as opening float (JR-12); {@code null} keeps everything
 */
public record CashCount(
        BigDecimal amount,
        @Nullable BigDecimal floatLeft,
        @Nullable String note,
        Instant at,
        CountAuthor author) {

    /** Count that keeps everything in the till. */
    public CashCount(BigDecimal amount, @Nullable String note, Instant at, CountAuthor author) {
        this(amount, null, note, at, author);
    }

    /** Count of the administrator, without explanation. */
    public CashCount(BigDecimal amount, Instant at, @Nullable UUID by) {
        this(amount, null, null, at, new CountAuthor(by, true));
    }

    /** What stays in the till. */
    BigDecimal kept() {
        return floatLeft == null ? amount : floatLeft;
    }
}
