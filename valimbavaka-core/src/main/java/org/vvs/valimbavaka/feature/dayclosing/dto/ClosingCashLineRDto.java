package org.vvs.valimbavaka.feature.dayclosing.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

import org.jspecify.annotations.Nullable;

import org.vvs.valimbavaka.feature.dayclosing.domain.ClosingCountStatus;

/**
 * Cash of one location (JR-06), in ariary. {@code expected} is the cash that should be in the till: {@code
 * openingFloat} left by the last closing, plus the cash of the sales (collected on delivery included, refunds
 * deducted), minus {@code cashExpenses}, the cash expenses of the day (DEP-01). {@code otherMethods} holds the mobile
 * money and card payments. All are {@code null} for a day closed before the cash was recorded. {@code counted}, {@code
 * gap} ({@code counted - expected}) and {@code countedAt} are {@code null} until the cash is counted; {@code floatLeft}
 * is the part of it that stays in the till for the next day, {@code null} when it was not said. {@code expected} and
 * {@code gap} are also {@code null} while a user counts blind (JR-09): {@code required} says that some cash is
 * expected. {@code seenGap}, for the administrator only, is the gap shown before a new count.
 */
public record ClosingCashLineRDto(
        UUID locationId,
        String code,
        String label,
        @Nullable BigDecimal expected,
        @Nullable BigDecimal otherMethods,
        @Nullable BigDecimal cashExpenses,
        @Nullable BigDecimal openingFloat,
        @Nullable BigDecimal counted,
        @Nullable BigDecimal floatLeft,
        @Nullable BigDecimal gap,
        @Nullable Instant countedAt,
        ClosingCountStatus status,
        boolean required,
        @Nullable String note,
        @Nullable BigDecimal seenGap) {}
