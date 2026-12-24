package org.vvs.valimbavaka.feature.dashboard.dto;

import java.math.BigDecimal;

import org.jspecify.annotations.Nullable;

/**
 * One figure of a period (DSH-05) next to that of the period before; {@code changePercent} is {@code null} when the
 * previous value is 0 or negative.
 */
public record PeriodKpiRDto(
        BigDecimal value,
        BigDecimal previousValue,
        @Nullable BigDecimal changePercent) {}
