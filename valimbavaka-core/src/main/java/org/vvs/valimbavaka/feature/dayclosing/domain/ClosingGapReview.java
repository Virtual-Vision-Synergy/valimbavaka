package org.vvs.valimbavaka.feature.dayclosing.domain;

import java.time.Instant;
import java.util.UUID;

import org.jspecify.annotations.Nullable;

/** Decision on a gap: the reason kept ({@code null} for the cash), a note, when and by whom. */
public record ClosingGapReview(
        @Nullable ClosingGapReason reason,
        @Nullable String note,
        Instant at,
        @Nullable UUID by) {}
