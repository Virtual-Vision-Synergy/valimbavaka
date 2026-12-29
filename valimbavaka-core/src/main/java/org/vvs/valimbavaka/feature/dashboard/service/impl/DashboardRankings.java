package org.vvs.valimbavaka.feature.dashboard.service.impl;

import java.math.BigDecimal;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Component;

import org.vvs.valimbavaka.feature.commission.service.CommissionFollowUpService;
import org.vvs.valimbavaka.feature.dashboard.dto.SellerPerformanceRDto;
import org.vvs.valimbavaka.feature.dashboard.dto.TopArticleRDto;
import org.vvs.valimbavaka.feature.report.domain.ReportFilter;
import org.vvs.valimbavaka.feature.report.domain.ReportPeriod;
import org.vvs.valimbavaka.feature.report.dto.ReportSellerRDto;
import org.vvs.valimbavaka.feature.report.service.ReportSalesService;
import org.vvs.valimbavaka.feature.user.dto.UserRDto;
import org.vvs.valimbavaka.feature.user.service.UserService;
import org.vvs.valimbavaka.shared.dto.PageQuery;

/** Best articles and results of the sellers over a period: the month (DSH-01) or the chosen days (DSH-05). */
@Component
class DashboardRankings {

    /** Number of best-selling articles kept from the ranking of the period. */
    static final int TOP_ARTICLES = 5;

    private static final PageQuery ALL_SELLERS = new PageQuery(1, 100, null, null, null);
    private static final BigDecimal NOTHING = BigDecimal.valueOf(0, 2);
    private static final Comparator<SellerPerformanceRDto> BEST_REVENUE_FIRST =
            Comparator.comparing(SellerPerformanceRDto::revenue).reversed().thenComparing(SellerPerformanceRDto::name);

    private final ReportSalesService reportSalesService;
    private final UserService userService;
    private final CommissionFollowUpService commissionFollowUpService;

    DashboardRankings(
            ReportSalesService reportSalesService,
            UserService userService,
            CommissionFollowUpService commissionFollowUpService) {
        this.reportSalesService = reportSalesService;
        this.userService = userService;
        this.commissionFollowUpService = commissionFollowUpService;
    }

    List<UserRDto> activeSellers() {
        return userService.getActiveSellers(ALL_SELLERS).items();
    }

    List<TopArticleRDto> topArticles(ReportPeriod period) {
        return reportSalesService.getRanking(new ReportFilter(period, null, null)).items().stream()
                .limit(TOP_ARTICLES)
                .map(article -> new TopArticleRDto(
                        article.articleId(), article.code(), article.name(), article.quantity(), article.revenue()))
                .toList();
    }

    /** Active sellers, at zero when they sold nothing, and the sellers deactivated since who did sell. */
    List<SellerPerformanceRDto> sellers(ReportPeriod period, List<UserRDto> activeSellers) {
        var totals = reportSalesService.getSellers(period).stream()
                .collect(Collectors.toMap(ReportSellerRDto::sellerId, Function.identity()));
        var users = new LinkedHashMap<UUID, UserRDto>();
        activeSellers.forEach(seller -> users.put(seller.id(), seller));
        totals.keySet().forEach(id -> users.computeIfAbsent(id, userService::getUserById));
        var achieved = commissionFollowUpService.getRevenueBySeller(users.keySet(), period.from(), period.to());
        return users.values().stream()
                .map(user -> performance(user, totals.get(user.id()), achieved.getOrDefault(user.id(), NOTHING)))
                .sorted(BEST_REVENUE_FIRST)
                .toList();
    }

    private static SellerPerformanceRDto performance(
            UserRDto user, @Nullable ReportSellerRDto total, BigDecimal achieved) {
        var revenue = total == null ? NOTHING : total.revenue();
        var count = total == null ? 0L : total.salesCount();
        var target = user.monthlyTarget();
        return new SellerPerformanceRDto(
                user.id(), fullName(user), revenue, count, target, target == null ? null : achieved);
    }

    static String fullName(UserRDto user) {
        return (user.firstName() + " " + user.lastName()).strip();
    }
}
