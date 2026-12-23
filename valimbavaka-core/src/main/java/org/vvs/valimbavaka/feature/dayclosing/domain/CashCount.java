package org.vvs.valimbavaka.feature.dayclosing.domain;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

import org.jspecify.annotations.Nullable;

/**
 * Cash counted in the till of a location: how much, how much of it stays there for the next day ({@code null} when it
 * was not said), when and by whom.
 */
public record CashCount(
        BigDecimal amount,
        @Nullable BigDecimal floatLeft,
        Instant at,
        @Nullable UUID by) {}
