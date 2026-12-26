package org.vvs.valimbavaka.feature.dayclosing.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

import org.jspecify.annotations.Nullable;

import org.vvs.valimbavaka.feature.dayclosing.domain.ClosingCountStatus;
import org.vvs.valimbavaka.feature.withdrawal.dto.WithdrawalPreparationRDto;

/**
 * Cash of one location (JR-06), in ariary. {@code expected} is the cash that should be in the till: {@code
 * openingFloat} left by the last closing, plus the cash of the sales (collected on delivery included, refunds
 * deducted), minus {@code cashExpenses}, the cash expenses of the day (DEP-01), and {@code withdrawals}, the cash
 * handed over (DEP-02), minus {@code returned}, the prepared cash put back in the till that day after the lock of its
 * own day (DEP-04). {@code otherMethods} holds the mobile money and card payments. All are {@code null} for a day
 * closed before the cash was recorded. {@code counted}, {@code gap} ({@code counted - expected}) and {@code countedAt}
 * are {@code null} until the cash is counted; {@code prepared} is the part of the counted cash put aside for the owner
 * by {@code preparation} and {@code floatLeft} the rest, which starts the next day. {@code suggestedFloat} is the float
 * kept the last evening some cash was put aside (JR-14), {@code null} if it never happened. {@code toHandOver} is what a
 * closing older than DEP-04 still had to hand over (JR-12) and {@code carriedOver} the part of {@code openingFloat} it
 * left. {@code cashReceived} is the cash of the sales and services. {@code required} says that some cash is expected.
 */
public record ClosingCashLineRDto(
        UUID locationId,
        String code,
        String label,
        @Nullable BigDecimal expected,
        @Nullable BigDecimal otherMethods,
        @Nullable BigDecimal cashExpenses,
        @Nullable BigDecimal withdrawals,
        @Nullable BigDecimal returned,
        @Nullable BigDecimal openingFloat,
        @Nullable BigDecimal carriedOver,
        @Nullable BigDecimal cashReceived,
        @Nullable BigDecimal counted,
        @Nullable BigDecimal floatLeft,
        @Nullable BigDecimal suggestedFloat,
        @Nullable BigDecimal prepared,
        @Nullable WithdrawalPreparationRDto preparation,
        @Nullable BigDecimal toHandOver,
        @Nullable BigDecimal gap,
        @Nullable Instant countedAt,
        ClosingCountStatus status,
        boolean required,
        @Nullable String note) {}
