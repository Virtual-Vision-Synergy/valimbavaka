package org.vvs.valimbavaka.feature.dayclosing.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

import org.jspecify.annotations.Nullable;

import org.vvs.valimbavaka.feature.dayclosing.domain.ClosingCountStatus;

/**
 * Cash of one location (JR-06), in ariary. {@code expected} is the cash that should be in the till: {@code
 * openingFloat} left by the last closing, plus the cash of the sales (collected on delivery included, refunds
 * deducted), minus {@code cashExpenses}, the cash expenses of the day (DEP-01), and {@code withdrawals}, the cash
 * handed over (DEP-02). {@code otherMethods} holds the mobile money and card payments. All are {@code null} for a day
 * closed before the cash was recorded. {@code counted}, {@code gap} ({@code counted - expected}) and {@code countedAt}
 * are {@code null} until the cash is counted; {@code floatLeft} is the part kept in the till and {@code toHandOver}
 * the rest, to hand over (JR-12); {@code carriedOver} is the part of {@code openingFloat} that the last closing still
 * had to hand over. {@code cashReceived} is the cash of the sales and services. {@code required} says that some cash is
 * expected.
 */
public record ClosingCashLineRDto(
        UUID locationId,
        String code,
        String label,
        @Nullable BigDecimal expected,
        @Nullable BigDecimal otherMethods,
        @Nullable BigDecimal cashExpenses,
        @Nullable BigDecimal withdrawals,
        @Nullable BigDecimal openingFloat,
        @Nullable BigDecimal carriedOver,
        @Nullable BigDecimal cashReceived,
        @Nullable BigDecimal counted,
        @Nullable BigDecimal floatLeft,
        @Nullable BigDecimal toHandOver,
        @Nullable BigDecimal gap,
        @Nullable Instant countedAt,
        ClosingCountStatus status,
        boolean required,
        @Nullable String note) {}
