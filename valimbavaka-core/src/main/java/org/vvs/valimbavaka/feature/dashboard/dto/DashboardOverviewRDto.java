package org.vvs.valimbavaka.feature.dashboard.dto;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

/**
 * Frame of the cockpit (DSH-01): state of today's business day, turnover of the month against its target, at most five
 * best-selling articles of the month and the performance of the sellers (every active one, plus those deactivated since
 * who sold), best turnover first. Fixed-size lists, not paged.
 */
public record DashboardOverviewRDto(
        LocalDate businessDate,
        Instant generatedAt,
        DayProgressRDto day,
        MonthGoalRDto month,
        List<TopArticleRDto> topArticles,
        List<SellerPerformanceRDto> sellers) {}
