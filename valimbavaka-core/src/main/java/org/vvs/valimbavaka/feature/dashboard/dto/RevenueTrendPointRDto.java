package org.vvs.valimbavaka.feature.dashboard.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

/** Turnover of one day of the trend: 0 without any sale, negative when the credit notes exceed the sales. */
public record RevenueTrendPointRDto(LocalDate date, BigDecimal revenue, long salesCount) {}
