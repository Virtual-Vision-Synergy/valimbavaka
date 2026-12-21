package org.vvs.valimbavaka.feature.report.service.impl;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;

import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import org.vvs.valimbavaka.feature.report.domain.ReportFilter;
import org.vvs.valimbavaka.feature.report.domain.ReportPeriod;
import org.vvs.valimbavaka.feature.report.domain.ReportShare;
import org.vvs.valimbavaka.feature.report.dto.ReportRangeRDto;
import org.vvs.valimbavaka.feature.report.dto.ReportRangesRDto;
import org.vvs.valimbavaka.feature.report.dto.ReportRankedArticleRDto;
import org.vvs.valimbavaka.feature.report.dto.ReportRankingRDto;
import org.vvs.valimbavaka.feature.report.dto.ReportSalesRDto;
import org.vvs.valimbavaka.feature.report.dto.ReportSellerRDto;
import org.vvs.valimbavaka.feature.report.dto.ReportTrendPointRDto;
import org.vvs.valimbavaka.feature.report.repository.ArticleSales;
import org.vvs.valimbavaka.feature.report.repository.RangeRevenue;
import org.vvs.valimbavaka.feature.report.repository.ReportSaleRepository;
import org.vvs.valimbavaka.feature.report.repository.SalesTotal;
import org.vvs.valimbavaka.feature.report.service.ReportSalesService;

@Service
@Transactional(readOnly = true)
public class ReportSalesServiceImpl implements ReportSalesService {

    private static final int MONEY_SCALE = 2;
    private static final int QUANTITY_SCALE = 3;
    private static final int SHARE_SCALE = 1;
    private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);

    /** Entry of the articles without a product range. */
    private static final String NO_RANGE = "Sans gamme";

    private static final Comparator<RangeRevenue> BIGGEST_RANGE_FIRST = Comparator.comparing(
                    (RangeRevenue row) -> toMoney(row.revenue()))
            .reversed()
            .thenComparing(RangeRevenue::label, Comparator.nullsLast(Comparator.naturalOrder()));

    private final ReportSaleRepository reportSaleRepository;

    ReportSalesServiceImpl(ReportSaleRepository reportSaleRepository) {
        this.reportSaleRepository = reportSaleRepository;
    }

    @Override
    public ReportSalesRDto getSales(ReportFilter filter) {
        var from = filter.period().from();
        var to = filter.period().to();
        var channelId = filter.salesChannelId();
        var rangeId = filter.rangeId();
        if (rangeId == null) {
            return toIndicators(reportSaleRepository.totals(from, to, channelId));
        }
        return toIndicators(reportSaleRepository.totalsByRange(from, to, channelId, rangeId));
    }

    /** Sales then credit notes, each summed by day in SQL; a day may be negative. */
    @Override
    public List<ReportTrendPointRDto> getTrend(ReportFilter filter) {
        var period = filter.period();
        var from = period.from();
        var to = period.to();
        var channelId = filter.salesChannelId();
        var rangeId = filter.rangeId();
        var revenueByPoint = new HashMap<LocalDate, BigDecimal>();
        for (var row : reportSaleRepository.dailySales(from, to, channelId, rangeId)) {
            revenueByPoint.merge(period.pointOf(row.day()), toMoney(row.revenue()), BigDecimal::add);
        }
        for (var row : reportSaleRepository.dailyReversals(from, to, channelId, rangeId)) {
            revenueByPoint.merge(
                    period.pointOf(row.day()), toMoney(row.revenue()).negate(), BigDecimal::add);
        }
        var empty = toMoney(null);
        return period.points().stream()
                .map(point -> new ReportTrendPointRDto(point, revenueByPoint.getOrDefault(point, empty)))
                .toList();
    }

    @Override
    public ReportRangesRDto getRanges(ReportFilter filter) {
        var period = filter.period();
        var rows = reportSaleRepository.revenueByRange(period.from(), period.to(), filter.salesChannelId()).stream()
                .sorted(BIGGEST_RANGE_FIRST)
                .toList();
        var revenues = rows.stream().map(row -> toMoney(row.revenue())).toList();
        var shares = ReportShare.distribute(revenues);
        var items = new ArrayList<ReportRangeRDto>();
        for (var index = 0; index < rows.size(); index++) {
            items.add(toRange(rows.get(index), revenues.get(index), shares.get(index)));
        }
        return new ReportRangesRDto(sum(revenues), items);
    }

    @Override
    public ReportRankingRDto getRanking(ReportFilter filter) {
        var period = filter.period();
        var channelId = filter.salesChannelId();
        var rangeId = filter.rangeId();
        var rows = reportSaleRepository.topArticles(period.from(), period.to(), channelId, rangeId);
        var revenues = reportSaleRepository.revenueByArticle(period.from(), period.to(), channelId, rangeId).stream()
                .map(ReportSalesServiceImpl::toMoney)
                .toList();
        // Without the articles in the red, no share can exceed 100 %
        var shareBase =
                sum(revenues.stream().filter(revenue -> revenue.signum() > 0).toList());
        var items = rows.stream().map(row -> toRankedArticle(row, shareBase)).toList();
        return new ReportRankingRDto(ReportSaleRepository.RANKING_SIZE, sum(revenues), items);
    }

    @Override
    public List<ReportSellerRDto> getSellers(ReportPeriod period) {
        return reportSaleRepository.revenueBySeller(period.from(), period.to()).stream()
                .map(row -> new ReportSellerRDto(row.sellerId(), toMoney(row.revenue()), row.salesCount()))
                .sorted(Comparator.comparing(ReportSellerRDto::revenue).reversed())
                .toList();
    }

    private static ReportRankedArticleRDto toRankedArticle(ArticleSales row, BigDecimal shareBase) {
        var revenue = toMoney(row.revenue());
        var quantity = (row.quantity() == null ? BigDecimal.ZERO : row.quantity())
                .setScale(QUANTITY_SCALE, RoundingMode.HALF_UP);
        var margin = row.lines() == row.costedLines() ? revenue.subtract(toMoney(row.cost())) : null;
        return new ReportRankedArticleRDto(
                row.articleId(), row.code(), row.name(), quantity, revenue, margin, percentOf(revenue, shareBase));
    }

    /** Share of the base in percent with one decimal (half up); 0.0 for a negative amount or an empty base. */
    private static BigDecimal percentOf(BigDecimal amount, BigDecimal base) {
        if (base.signum() <= 0 || amount.signum() <= 0) {
            return BigDecimal.valueOf(0, SHARE_SCALE);
        }
        return amount.multiply(HUNDRED).divide(base, SHARE_SCALE, RoundingMode.HALF_UP);
    }

    private static ReportRangeRDto toRange(RangeRevenue row, BigDecimal revenue, BigDecimal share) {
        var label = row.label() == null ? NO_RANGE : row.label();
        return new ReportRangeRDto(row.rangeId(), row.code(), label, revenue, share);
    }

    private static BigDecimal sum(List<BigDecimal> amounts) {
        return amounts.stream().reduce(toMoney(null), BigDecimal::add);
    }

    private static BigDecimal toMoney(@Nullable BigDecimal amount) {
        var value = amount == null ? BigDecimal.ZERO : amount;
        return value.setScale(MONEY_SCALE, RoundingMode.HALF_UP);
    }

    private static ReportSalesRDto toIndicators(SalesTotal total) {
        var revenue = toMoney(total.revenue());
        var basket = toMoney(null);
        if (total.salesCount() > 0 && revenue.signum() > 0) {
            basket = revenue.divide(BigDecimal.valueOf(total.salesCount()), MONEY_SCALE, RoundingMode.HALF_UP);
        }
        return new ReportSalesRDto(revenue, total.salesCount(), basket);
    }
}
