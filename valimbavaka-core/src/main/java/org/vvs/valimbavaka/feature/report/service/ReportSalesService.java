package org.vvs.valimbavaka.feature.report.service;

import java.util.List;

import org.vvs.valimbavaka.feature.report.domain.ReportFilter;
import org.vvs.valimbavaka.feature.report.domain.ReportPeriod;
import org.vvs.valimbavaka.feature.report.dto.ReportRangesRDto;
import org.vvs.valimbavaka.feature.report.dto.ReportRankingRDto;
import org.vvs.valimbavaka.feature.report.dto.ReportSalesRDto;
import org.vvs.valimbavaka.feature.report.dto.ReportSellerRDto;
import org.vvs.valimbavaka.feature.report.dto.ReportTrendPointRDto;

/**
 * Sales aggregate of a filtered period (RPT-01), the building block of the reports and of the dashboard, summed in SQL.
 * The turnover of a period is the net amount of the sales of its business days minus that of the credit notes issued
 * within it for sales of an earlier, closed day: it may be negative, and a closed day never changes. Call it with
 * {@code filter.period().previous()} for the comparison period (RPT-02).
 */
public interface ReportSalesService {

    /** Turnover, number of sales and average basket of the period, restricted to the channel and range if any. */
    ReportSalesRDto getSales(ReportFilter filter);

    /**
     * Turnover curve of the period (RPT-03): one point per business day (day or month period) or per month (year
     * period), same filters as {@link #getSales}; a point without sale is 0, so the series has no gap; a point may be
     * negative.
     */
    List<ReportTrendPointRDto> getTrend(ReportFilter filter);

    /**
     * Turnover split by product range (RPT-04), one SQL aggregate: the ranges that sold something, biggest first, with
     * their share in percent (one decimal, adding up to exactly 100.0). The articles without a range make one entry,
     * so the entries add up to {@link #getSales}. Only the period and the channel of the filter
     * apply: the range of the filter is ignored, since a single range would always be 100 %.
     */
    ReportRangesRDto getRanges(ReportFilter filter);

    /**
     * Best-selling articles (RPT-05), one SQL aggregate cut in the database: at most
     * {@code ReportSaleRepository.RANKING_SIZE} articles, biggest turnover first (ties: name, then code), with the
     * quantity, the margin and the share of the turnover of the articles sold. Period, channel and range
     * of the filter all apply.
     */
    ReportRankingRDto getRanking(ReportFilter filter);

    /** Turnover and number of sales of each seller who sold in the period, biggest turnover first (DSH-01). */
    List<ReportSellerRDto> getSellers(ReportPeriod period);
}
