package org.vvs.valimbavaka.feature.dayclosing.domain;

import java.math.BigDecimal;
import java.time.Instant;

import org.jspecify.annotations.Nullable;

/** What one count says: the counted and the theoretical quantity, the explanation of a gap, when and by whom. */
public record CountResult(
        BigDecimal counted,
        BigDecimal theoretical,
        @Nullable ClosingGapReason reason,
        @Nullable String note,
        Instant countedAt,
        CountAuthor author) {

    /** Count of the administrator, without note. */
    public CountResult(
            BigDecimal counted, BigDecimal theoretical, @Nullable ClosingGapReason reason, Instant countedAt) {
        this(counted, theoretical, reason, null, countedAt, new CountAuthor(null, true));
    }

    /** True when the counted quantity differs from the theoretical one. */
    public boolean hasGap() {
        return counted.compareTo(theoretical) != 0;
    }

    /** Counted minus theoretical quantity. */
    public BigDecimal gap() {
        return counted.subtract(theoretical);
    }
}
