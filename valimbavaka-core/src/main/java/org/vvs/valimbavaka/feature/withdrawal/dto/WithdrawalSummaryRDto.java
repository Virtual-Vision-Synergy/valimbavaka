package org.vvs.valimbavaka.feature.withdrawal.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Withdrawals done in a period (DEP-02), cancelled ones left out. {@code pendingCount} and {@code pendingTotal} are the
 * prepared ones that nobody confirmed yet (DEP-04), whatever their day.
 */
public record WithdrawalSummaryRDto(
        LocalDate from, LocalDate to, long count, BigDecimal total, long pendingCount, BigDecimal pendingTotal) {}
