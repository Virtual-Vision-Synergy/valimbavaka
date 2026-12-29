package org.vvs.valimbavaka.feature.dashboard.service.impl;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.Objects;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import org.vvs.valimbavaka.feature.dashboard.dto.DashboardOverviewRDto;
import org.vvs.valimbavaka.feature.dashboard.dto.DayProgressRDto;
import org.vvs.valimbavaka.feature.dashboard.dto.MonthGoalRDto;
import org.vvs.valimbavaka.feature.dashboard.dto.SellerPerformanceRDto;
import org.vvs.valimbavaka.feature.dashboard.service.DashboardOverviewService;
import org.vvs.valimbavaka.feature.day.service.BusinessDayService;
import org.vvs.valimbavaka.feature.report.domain.ReportFilter;
import org.vvs.valimbavaka.feature.report.domain.ReportGranularity;
import org.vvs.valimbavaka.feature.report.domain.ReportPeriod;
import org.vvs.valimbavaka.feature.report.service.ReportSalesService;
import org.vvs.valimbavaka.feature.user.dto.UserRDto;
import org.vvs.valimbavaka.feature.user.service.UserService;

@Service
@Transactional(readOnly = true)
public class DashboardOverviewServiceImpl implements DashboardOverviewService {

    private final BusinessDayService businessDayService;
    private final ReportSalesService reportSalesService;
    private final UserService userService;
    private final DashboardRankings rankings;
    private final Clock clock;

    DashboardOverviewServiceImpl(
            BusinessDayService businessDayService,
            ReportSalesService reportSalesService,
            UserService userService,
            DashboardRankings rankings,
            Clock clock) {
        this.businessDayService = businessDayService;
        this.reportSalesService = reportSalesService;
        this.userService = userService;
        this.rankings = rankings;
        this.clock = clock;
    }

    @Override
    public DashboardOverviewRDto getOverview() {
        var today = LocalDate.now(clock.withZone(DashboardServiceImpl.BUSINESS_ZONE));
        var month = ReportPeriod.containing(ReportGranularity.MONTH, today);
        var activeSellers = rankings.activeSellers();
        var revenue =
                reportSalesService.getSales(new ReportFilter(month, null, null)).revenue();
        var sellers = rankings.sellers(month, activeSellers);
        return new DashboardOverviewRDto(
                today,
                clock.instant(),
                dayProgress(),
                goal(revenue, activeSellers, sellers),
                rankings.topArticles(month),
                sellers);
    }

    private DayProgressRDto dayProgress() {
        var day = businessDayService.findToday();
        if (day == null) {
            return new DayProgressRDto(null, null, null, null);
        }
        var openedBy =
                day.createdBy() == null ? null : DashboardRankings.fullName(userService.getUserById(day.createdBy()));
        return new DayProgressRDto(day.status(), day.createdAt(), openedBy, businessDayService.findTodayClosingTime());
    }

    /** Targets of the active sellers who have one, and what these same sellers achieved: the sum of their rows. */
    private static MonthGoalRDto goal(
            BigDecimal revenue, List<UserRDto> activeSellers, List<SellerPerformanceRDto> sellers) {
        var activeIds = activeSellers.stream().map(UserRDto::id).collect(Collectors.toSet());
        var withTarget = sellers.stream()
                .filter(seller -> seller.target() != null && activeIds.contains(seller.sellerId()))
                .toList();
        if (withTarget.isEmpty()) {
            return new MonthGoalRDto(revenue, null, null);
        }
        return new MonthGoalRDto(
                revenue,
                sum(withTarget, SellerPerformanceRDto::target),
                sum(withTarget, SellerPerformanceRDto::achieved));
    }

    private static BigDecimal sum(
            List<SellerPerformanceRDto> sellers, Function<SellerPerformanceRDto, @Nullable BigDecimal> amount) {
        return sellers.stream().map(amount).filter(Objects::nonNull).reduce(BigDecimal.ZERO, BigDecimal::add);
    }
}
