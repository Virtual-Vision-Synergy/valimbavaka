package org.vvs.valimbavaka.feature.withdrawal.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

/** Validated withdrawals of a period (DEP-02), cancelled ones left out. */
public record WithdrawalSummaryRDto(LocalDate from, LocalDate to, long count, BigDecimal total) {}
