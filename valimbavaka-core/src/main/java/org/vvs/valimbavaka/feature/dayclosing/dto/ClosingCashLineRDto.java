package org.vvs.valimbavaka.feature.dayclosing.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

import org.jspecify.annotations.Nullable;

/**
 * Cash of one location (JR-06), in ariary. {@code expected} is the cash the sales of the day should have left in the
 * till (cash collected on delivery included, refunds and cash expenses of the day deducted), {@code otherMethods} the
 * mobile money and card payments, {@code cashExpenses} the expenses already taken off (DEP-01). All are {@code null}
 * for a day closed before the cash was recorded. {@code counted}, {@code gap} ({@code counted - expected}) and {@code
 * countedAt} are {@code null} until the cash is counted.
 */
public record ClosingCashLineRDto(
        UUID locationId,
        String code,
        String label,
        @Nullable BigDecimal expected,
        @Nullable BigDecimal otherMethods,
        @Nullable BigDecimal cashExpenses,
        @Nullable BigDecimal counted,
        @Nullable BigDecimal gap,
        @Nullable Instant countedAt) {}
