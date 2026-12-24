package org.vvs.valimbavaka.feature.dashboard.dto;

import java.time.LocalDate;
import java.util.List;

import org.vvs.valimbavaka.feature.report.dto.ReportTrendPointRDto;

/**
 * Dashboard of the business days {@code [from, to]} (DSH-05), compared with as many days just before. {@code points}
 * has one entry per day, oldest first, 0 without sale. The lists are bounded (days of the period, active ranges and
 * channels, best articles, sellers), hence not paged. The monthly {@code target} of a seller is only given for a whole
 * calendar month or for the current month up to today: it says nothing about other days.
 */
public record DashboardPeriodRDto(
        LocalDate from,
        LocalDate to,
        LocalDate previousFrom,
        LocalDate previousTo,
        PeriodKpisRDto kpis,
        List<ReportTrendPointRDto> points,
        List<RangeShareRDto> byRange,
        List<ChannelShareRDto> byChannel,
        List<TopArticleRDto> topArticles,
        List<SellerPerformanceRDto> sellers) {}
