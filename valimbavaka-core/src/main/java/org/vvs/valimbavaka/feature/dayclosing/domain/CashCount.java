package org.vvs.valimbavaka.feature.dayclosing.domain;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

import org.jspecify.annotations.Nullable;

/**
 * Cash counted in the till of a location, prepared cash included (DEP-04): how much, why it has a gap, when and by
 * whom.
 */
public record CashCount(BigDecimal amount, @Nullable String note, Instant at, CountAuthor author) {

    /** Count of the administrator, without explanation. */
    public CashCount(BigDecimal amount, Instant at, @Nullable UUID by) {
        this(amount, null, at, new CountAuthor(by, true));
    }
}
