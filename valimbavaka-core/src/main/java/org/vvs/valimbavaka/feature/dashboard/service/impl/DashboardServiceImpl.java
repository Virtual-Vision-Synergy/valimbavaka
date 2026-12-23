package org.vvs.valimbavaka.feature.dashboard.service.impl;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.HashSet;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import org.vvs.valimbavaka.feature.dashboard.dto.DashboardRDto;
import org.vvs.valimbavaka.feature.dashboard.dto.DeliveryKpiRDto;
import org.vvs.valimbavaka.feature.dashboard.dto.RevenueKpiRDto;
import org.vvs.valimbavaka.feature.dashboard.dto.SalesKpiRDto;
import org.vvs.valimbavaka.feature.dashboard.dto.StockGapKpiRDto;
import org.vvs.valimbavaka.feature.dashboard.service.DashboardService;
import org.vvs.valimbavaka.feature.day.domain.DayStatus;
import org.vvs.valimbavaka.feature.day.dto.BusinessDayRDto;
import org.vvs.valimbavaka.feature.day.service.BusinessDayService;
import org.vvs.valimbavaka.feature.dayclosing.dto.ClosingGapRDto;
import org.vvs.valimbavaka.feature.dayclosing.dto.ClosingLineRDto;
import org.vvs.valimbavaka.feature.dayclosing.service.DayClosingService;
import org.vvs.valimbavaka.feature.delivery.domain.DeliveryStatus;
import org.vvs.valimbavaka.feature.delivery.service.DeliveryDayService;
import org.vvs.valimbavaka.feature.expense.service.ExpenseService;
import org.vvs.valimbavaka.feature.report.domain.ReportFilter;
import org.vvs.valimbavaka.feature.report.domain.ReportGranularity;
import org.vvs.valimbavaka.feature.report.domain.ReportPeriod;
import org.vvs.valimbavaka.feature.report.domain.ReportVariation;
import org.vvs.valimbavaka.feature.report.dto.ReportSalesRDto;
import org.vvs.valimbavaka.feature.report.service.ReportSalesService;
import org.vvs.valimbavaka.feature.sale.service.ChannelDashboardService;

@Service
@Transactional(readOnly = true)
public class DashboardServiceImpl implements DashboardService {

    static final ZoneId BUSINESS_ZONE = ZoneId.of("Indian/Antananarivo");

    private final BusinessDayService businessDayService;
    private final ReportSalesService reportSalesService;
    private final ChannelDashboardService channelDashboardService;
    private final DeliveryDayService deliveryDayService;
    private final DayClosingService dayClosingService;
    private final ExpenseService expenseService;
    private final Clock clock;

    DashboardServiceImpl(
            BusinessDayService businessDayService,
            ReportSalesService reportSalesService,
            ChannelDashboardService channelDashboardService,
            DeliveryDayService deliveryDayService,
            DayClosingService dayClosingService,
            ExpenseService expenseService,
            Clock clock) {
        this.businessDayService = businessDayService;
        this.reportSalesService = reportSalesService;
        this.channelDashboardService = channelDashboardService;
        this.deliveryDayService = deliveryDayService;
        this.dayClosingService = dayClosingService;
        this.expenseService = expenseService;
        this.clock = clock;
    }

    @Override
    public DashboardRDto getDashboard() {
        var now = clock.instant();
        var date = LocalDate.now(clock.withZone(BUSINESS_ZONE));
        var day = businessDayService.findToday();
        var period = ReportPeriod.containing(ReportGranularity.DAY, date);
        var today = reportSalesService.getSales(new ReportFilter(period, null, null));
        var yesterday = reportSalesService.getSales(new ReportFilter(period.previous(), null, null));
        var channels = channelDashboardService.getDashboard(date, date).channels();
        return new DashboardRDto(
                date,
                day == null ? null : day.status(),
                now,
                revenue(today, yesterday, expenseService.getSummary(date, date).total()),
                new SalesKpiRDto(today.salesCount(), yesterday.salesCount(), today.averageBasket(), channels),
                deliveries(date),
                day == null ? null : stockGap(day));
    }

    private static RevenueKpiRDto revenue(ReportSalesRDto today, ReportSalesRDto yesterday, BigDecimal expenses) {
        var change = ReportVariation.percent(today.revenue(), yesterday.revenue());
        var net = today.revenue().subtract(expenses);
        return new RevenueKpiRDto(today.revenue(), yesterday.revenue(), change, expenses, net);
    }

    private DeliveryKpiRDto deliveries(LocalDate date) {
        var counts = deliveryDayService.countByStatus(date);
        long delivered = counts.getOrDefault(DeliveryStatus.DELIVERED, 0L);
        long onRound = counts.getOrDefault(DeliveryStatus.ON_ROUND, 0L);
        long toPrepare = counts.getOrDefault(DeliveryStatus.TO_PREPARE, 0L);
        long failed = counts.getOrDefault(DeliveryStatus.FAILED, 0L);
        long cancelled = counts.getOrDefault(DeliveryStatus.CANCELLED, 0L);
        return new DeliveryKpiRDto(
                delivered + onRound + toPrepare + failed, delivered, onRound, toPrepare, failed, cancelled);
    }

    /** Closed day: the gaps frozen by the lock (JR-06), whatever moves afterwards; otherwise the gaps of the moment. */
    private StockGapKpiRDto stockGap(BusinessDayRDto day) {
        return day.status() == DayStatus.CLOSED ? frozenGap(day.id()) : currentGap();
    }

    private StockGapKpiRDto frozenGap(UUID businessDayId) {
        var gaps = dayClosingService.getFrozenGaps(businessDayId);
        var units = gaps.stream().map(ClosingGapRDto::units).reduce(BigDecimal.ZERO, BigDecimal::add);
        var articles = gaps.stream().map(ClosingGapRDto::articleId).distinct().count();
        return new StockGapKpiRDto(units, articles);
    }

    /** Signed sum of the line gaps of the closing reconciliation and number of articles concerned. */
    private StockGapKpiRDto currentGap() {
        var units = BigDecimal.ZERO;
        var articles = new HashSet<UUID>();
        for (var location : dayClosingService.getClosing(null).locations()) {
            for (var line : location.lines()) {
                var gap = gapOf(line);
                if (gap.signum() != 0) {
                    units = units.add(gap);
                    articles.add(line.articleId());
                }
            }
        }
        return new StockGapKpiRDto(units, articles.size());
    }

    /** The gap on the evening count when there is one (JR-05), on the system stock before. */
    private static BigDecimal gapOf(ClosingLineRDto line) {
        var counted = line.counted();
        return counted == null ? line.gap() : counted.subtract(line.theoretical());
    }
}
