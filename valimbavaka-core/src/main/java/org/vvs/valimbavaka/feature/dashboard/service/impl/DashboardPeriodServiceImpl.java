package org.vvs.valimbavaka.feature.dashboard.service.impl;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;

import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import org.vvs.valimbavaka.core.exception.BusinessException;
import org.vvs.valimbavaka.feature.dashboard.dto.DashboardPeriodRDto;
import org.vvs.valimbavaka.feature.dashboard.dto.PeriodKpiRDto;
import org.vvs.valimbavaka.feature.dashboard.dto.PeriodKpisRDto;
import org.vvs.valimbavaka.feature.dashboard.dto.SellerPerformanceRDto;
import org.vvs.valimbavaka.feature.dashboard.service.DashboardPeriodService;
import org.vvs.valimbavaka.feature.dashboard.service.RevenueSplitService;
import org.vvs.valimbavaka.feature.expense.service.ExpenseService;
import org.vvs.valimbavaka.feature.report.domain.ReportFilter;
import org.vvs.valimbavaka.feature.report.domain.ReportGranularity;
import org.vvs.valimbavaka.feature.report.domain.ReportPeriod;
import org.vvs.valimbavaka.feature.report.domain.ReportVariation;
import org.vvs.valimbavaka.feature.report.service.ReportSalesService;

@Service
@Transactional(readOnly = true)
public class DashboardPeriodServiceImpl implements DashboardPeriodService {

    private static final int DEFAULT_DAYS = 7;

    private final ReportSalesService reportSalesService;
    private final RevenueSplitService revenueSplitService;
    private final ExpenseService expenseService;
    private final DashboardRankings rankings;
    private final Clock clock;

    DashboardPeriodServiceImpl(
            ReportSalesService reportSalesService,
            RevenueSplitService revenueSplitService,
            ExpenseService expenseService,
            DashboardRankings rankings,
            Clock clock) {
        this.reportSalesService = reportSalesService;
        this.revenueSplitService = revenueSplitService;
        this.expenseService = expenseService;
        this.rankings = rankings;
        this.clock = clock;
    }

    @Override
    public DashboardPeriodRDto getPeriod(@Nullable LocalDate from, @Nullable LocalDate to) {
        var period = period(from, to);
        var previous = period.previous();
        return new DashboardPeriodRDto(
                period.from(),
                period.to(),
                previous.from(),
                previous.to(),
                kpis(period, previous),
                reportSalesService.getTrend(new ReportFilter(period, null, null)),
                revenueSplitService.getRanges(period),
                revenueSplitService.getChannels(period),
                rankings.topArticles(period),
                sellers(period));
    }

    private ReportPeriod period(@Nullable LocalDate from, @Nullable LocalDate to) {
        if (from == null && to == null) {
            return ReportPeriod.between(today().minusDays(DEFAULT_DAYS - 1L), today());
        }
        if (from == null || to == null) {
            throw new BusinessException("Indiquez la date de début et la date de fin de la période.");
        }
        if (from.isAfter(to)) {
            throw new BusinessException("La date de début doit précéder la date de fin.");
        }
        if (ChronoUnit.DAYS.between(from, to) >= MAX_PERIOD_DAYS) {
            throw new BusinessException("La période ne peut pas dépasser %d jours.".formatted(MAX_PERIOD_DAYS));
        }
        return ReportPeriod.between(from, to);
    }

    private PeriodKpisRDto kpis(ReportPeriod period, ReportPeriod previous) {
        var sales = reportSalesService.getSales(new ReportFilter(period, null, null));
        var salesBefore = reportSalesService.getSales(new ReportFilter(previous, null, null));
        var expenses = expenses(period);
        var expensesBefore = expenses(previous);
        return new PeriodKpisRDto(
                kpi(sales.revenue(), salesBefore.revenue()),
                kpi(expenses, expensesBefore),
                kpi(sales.revenue().subtract(expenses), salesBefore.revenue().subtract(expensesBefore)),
                kpi(BigDecimal.valueOf(sales.salesCount()), BigDecimal.valueOf(salesBefore.salesCount())),
                kpi(sales.averageBasket(), salesBefore.averageBasket()));
    }

    private BigDecimal expenses(ReportPeriod period) {
        return expenseService.getSummary(period.from(), period.to()).total();
    }

    private static PeriodKpiRDto kpi(BigDecimal value, BigDecimal previousValue) {
        return new PeriodKpiRDto(value, previousValue, ReportVariation.percent(value, previousValue));
    }

    /** The monthly target is left out of a period that is not a month: it says nothing about other days. */
    private List<SellerPerformanceRDto> sellers(ReportPeriod period) {
        var sellers = rankings.sellers(period, rankings.activeSellers());
        return isMonth(period)
                ? sellers
                : sellers.stream()
                        .map(seller -> new SellerPerformanceRDto(
                                seller.sellerId(), seller.name(), seller.revenue(), seller.salesCount(), null, null))
                        .toList();
    }

    /** A whole calendar month, or the current one from its first day to today. */
    private boolean isMonth(ReportPeriod period) {
        var month = ReportPeriod.containing(ReportGranularity.MONTH, period.from());
        var isCurrentToDate = period.to().equals(today()) && period.to().isBefore(month.to());
        return period.from().equals(month.from()) && (period.to().equals(month.to()) || isCurrentToDate);
    }

    private LocalDate today() {
        return LocalDate.now(clock.withZone(DashboardServiceImpl.BUSINESS_ZONE));
    }
}
