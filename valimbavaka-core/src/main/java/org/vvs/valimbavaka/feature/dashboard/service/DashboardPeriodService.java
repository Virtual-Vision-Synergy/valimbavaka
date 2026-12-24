package org.vvs.valimbavaka.feature.dashboard.service;

import java.time.LocalDate;

import org.jspecify.annotations.Nullable;

import org.vvs.valimbavaka.feature.dashboard.dto.DashboardPeriodRDto;

/**
 * Dashboard of a chosen period (DSH-05). Like {@link DashboardService}, it computes no turnover of its own: sales come
 * from the sales report, channels from the channel dashboard, expenses from the expenses feature.
 */
public interface DashboardPeriodService {

    /** Longest period, both days included. */
    int MAX_PERIOD_DAYS = 366;

    /**
     * Figures of the business days {@code [from, to]}; without any date, the last 7 days (Madagascar time). 422 if one
     * date only is given, if the period is reversed or if it is longer than {@link #MAX_PERIOD_DAYS} days.
     */
    DashboardPeriodRDto getPeriod(@Nullable LocalDate from, @Nullable LocalDate to);
}
