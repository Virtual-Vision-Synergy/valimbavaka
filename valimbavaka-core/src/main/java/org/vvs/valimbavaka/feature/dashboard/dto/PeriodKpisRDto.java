package org.vvs.valimbavaka.feature.dashboard.dto;

/** Figures of a period (DSH-05); {@code net} is the turnover left once the internal expenses are paid. */
public record PeriodKpisRDto(
        PeriodKpiRDto revenue,
        PeriodKpiRDto expenses,
        PeriodKpiRDto net,
        PeriodKpiRDto salesCount,
        PeriodKpiRDto averageBasket) {}
