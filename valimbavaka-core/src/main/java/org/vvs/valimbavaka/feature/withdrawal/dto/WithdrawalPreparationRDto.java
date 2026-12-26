package org.vvs.valimbavaka.feature.withdrawal.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

import org.vvs.valimbavaka.feature.withdrawal.domain.WithdrawalStatus;

/** Withdrawal prepared by a closing (DEP-04), as its till sees it; {@code status} follows it after the lock. */
public record WithdrawalPreparationRDto(
        UUID id,
        String number,
        UUID stockLocationId,
        BigDecimal amount,
        WithdrawalStatus status,
        String recordedByName,
        Instant createdAt) {}
