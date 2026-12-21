package org.vvs.valimbavaka.feature.dayclosing.domain;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

import org.jspecify.annotations.Nullable;

/** Cash counted in the till of a location: how much, when and by whom. */
public record CashCount(
        BigDecimal amount, Instant at, @Nullable UUID by) {}
