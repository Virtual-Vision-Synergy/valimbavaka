package org.vvs.valimbavaka.feature.dayclosing.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import org.jspecify.annotations.Nullable;

import org.vvs.valimbavaka.feature.dayclosing.domain.ClosingGapReason;
import org.vvs.valimbavaka.feature.dayclosing.domain.ClosingGapStatus;

/**
 * Gap found by the lock of a day (JR-09). {@code articleId}, {@code reference} and {@code name} are {@code null} for
 * the cash of the location. {@code handOver} says that the cash was prepared for {@code expected} and received for
 * {@code counted} (DEP-04). {@code gap} is {@code counted - expected}, in units or in ariary for the cash; {@code
 * value} its signed value in ariary. {@code seenGap} is the gap shown to the seller, when the last count differs from
 * the one that showed it.
 */
public record ClosingGapEntryRDto(
        UUID id,
        LocalDate businessDate,
        String location,
        boolean handOver,
        @Nullable UUID articleId,
        @Nullable String reference,
        @Nullable String name,
        BigDecimal expected,
        BigDecimal counted,
        BigDecimal gap,
        BigDecimal value,
        @Nullable BigDecimal seenGap,
        @Nullable ClosingGapReason reason,
        @Nullable String note,
        @Nullable String countedBy,
        List<ClosingGapHintRDto> hints,
        ClosingGapStatus status,
        @Nullable ClosingGapReason finalReason,
        @Nullable String reviewNote,
        @Nullable Instant reviewedAt,
        @Nullable String reviewedBy) {}
