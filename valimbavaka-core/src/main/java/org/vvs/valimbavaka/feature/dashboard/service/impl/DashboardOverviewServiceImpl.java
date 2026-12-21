package org.vvs.valimbavaka.feature.dashboard.service.impl;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import org.vvs.valimbavaka.feature.dashboard.dto.DashboardOverviewRDto;
import org.vvs.valimbavaka.feature.dashboard.dto.DayProgressRDto;
import org.vvs.valimbavaka.feature.dashboard.dto.MonthGoalRDto;
import org.vvs.valimbavaka.feature.dashboard.dto.SellerPerformanceRDto;
import org.vvs.valimbavaka.feature.dashboard.dto.TopArticleRDto;
import org.vvs.valimbavaka.feature.dashboard.service.DashboardOverviewService;
import org.vvs.valimbavaka.feature.day.service.BusinessDayService;
import org.vvs.valimbavaka.feature.report.domain.ReportFilter;
import org.vvs.valimbavaka.feature.report.domain.ReportGranularity;
import org.vvs.valimbavaka.feature.report.domain.ReportPeriod;
import org.vvs.valimbavaka.feature.report.dto.ReportSellerRDto;
import org.vvs.valimbavaka.feature.report.service.ReportSalesService;
import org.vvs.valimbavaka.feature.user.dto.UserRDto;
import org.vvs.valimbavaka.feature.user.service.UserService;
import org.vvs.valimbavaka.shared.dto.PageQuery;

@Service
@Transactional(readOnly = true)
public class DashboardOverviewServiceImpl implements DashboardOverviewService {

    /** Number of best-selling articles kept from the ranking of the month. */
    static final int TOP_ARTICLES = 5;

    private static final PageQuery ALL_SELLERS = new PageQuery(1, 100, null, null, null);
    private static final BigDecimal NOTHING = BigDecimal.valueOf(0, 2);
    private static final Comparator<SellerPerformanceRDto> BEST_REVENUE_FIRST =
            Comparator.comparing(SellerPerformanceRDto::revenue).reversed().thenComparing(SellerPerformanceRDto::name);

    private final BusinessDayService businessDayService;
    private final ReportSalesService reportSalesService;
    private final UserService userService;
    private final Clock clock;

    DashboardOverviewServiceImpl(
            BusinessDayService businessDayService,
            ReportSalesService reportSalesService,
            UserService userService,
            Clock clock) {
        this.businessDayService = businessDayService;
        this.reportSalesService = reportSalesService;
        this.userService = userService;
        this.clock = clock;
    }

    @Override
    public DashboardOverviewRDto getOverview() {
        var today = LocalDate.now(clock.withZone(DashboardServiceImpl.BUSINESS_ZONE));
        var month = ReportPeriod.containing(ReportGranularity.MONTH, today);
        var activeSellers = userService.getActiveSellers(ALL_SELLERS).items();
        var revenue =
                reportSalesService.getSales(new ReportFilter(month, null, null)).revenue();
        return new DashboardOverviewRDto(
                today,
                clock.instant(),
                dayProgress(),
                new MonthGoalRDto(revenue, target(activeSellers)),
                topArticles(month),
                sellers(month, activeSellers));
    }

    private DayProgressRDto dayProgress() {
        var day = businessDayService.findToday();
        if (day == null) {
            return new DayProgressRDto(null, null, null, null);
        }
        var openedBy = day.createdBy() == null ? null : fullName(userService.getUserById(day.createdBy()));
        return new DayProgressRDto(day.status(), day.createdAt(), openedBy, businessDayService.findTodayClosingTime());
    }

    /** Sum of the targets that are set; {@code null} when there is none. */
    private static @Nullable BigDecimal target(List<UserRDto> sellers) {
        var target = sellers.stream()
                .map(UserRDto::monthlyTarget)
                .filter(Objects::nonNull)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        return target.signum() > 0 ? target : null;
    }

    private List<TopArticleRDto> topArticles(ReportPeriod month) {
        return reportSalesService.getRanking(new ReportFilter(month, null, null)).items().stream()
                .limit(TOP_ARTICLES)
                .map(article -> new TopArticleRDto(
                        article.articleId(), article.code(), article.name(), article.quantity(), article.revenue()))
                .toList();
    }

    /** Active sellers, at zero when they sold nothing, and the sellers deactivated since who did sell. */
    private List<SellerPerformanceRDto> sellers(ReportPeriod month, List<UserRDto> activeSellers) {
        var totals = reportSalesService.getSellers(month).stream()
                .collect(Collectors.toMap(ReportSellerRDto::sellerId, Function.identity()));
        var users = new LinkedHashMap<UUID, UserRDto>();
        activeSellers.forEach(seller -> users.put(seller.id(), seller));
        totals.keySet().forEach(id -> users.computeIfAbsent(id, userService::getUserById));
        return users.values().stream()
                .map(user -> performance(user, totals.get(user.id())))
                .sorted(BEST_REVENUE_FIRST)
                .toList();
    }

    private static SellerPerformanceRDto performance(UserRDto user, @Nullable ReportSellerRDto total) {
        var revenue = total == null ? NOTHING : total.revenue();
        var count = total == null ? 0L : total.salesCount();
        return new SellerPerformanceRDto(user.id(), fullName(user), revenue, count, user.monthlyTarget());
    }

    private static String fullName(UserRDto user) {
        return (user.firstName() + " " + user.lastName()).strip();
    }
}
