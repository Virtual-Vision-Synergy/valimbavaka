package org.vvs.valimbavaka.feature.withdrawal.domain;

import java.time.LocalDate;

import org.jspecify.annotations.Nullable;

/** Period (both days included) and optional status of the list of withdrawals; {@code null} = all. */
public record WithdrawalFilter(
        LocalDate from, LocalDate to, @Nullable WithdrawalStatus status) {}
