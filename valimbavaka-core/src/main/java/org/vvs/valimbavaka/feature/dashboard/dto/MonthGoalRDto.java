package org.vvs.valimbavaka.feature.dashboard.dto;

import java.math.BigDecimal;

import org.jspecify.annotations.Nullable;

/**
 * Net turnover of the current month and its target (DSH-01): the sum of the monthly targets of the active sellers,
 * {@code null} when none of them has one.
 */
public record MonthGoalRDto(BigDecimal revenue, @Nullable BigDecimal target) {}
