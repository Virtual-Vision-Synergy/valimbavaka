package org.vvs.valimbavaka.feature.dashboard.service.impl;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import org.vvs.valimbavaka.feature.dashboard.dto.ChannelShareRDto;
import org.vvs.valimbavaka.feature.dashboard.dto.RangeShareRDto;
import org.vvs.valimbavaka.feature.dashboard.dto.RevenueSplitRDto;
import org.vvs.valimbavaka.feature.dashboard.service.RevenueSplitService;
import org.vvs.valimbavaka.feature.referential.service.ReferentialService;
import org.vvs.valimbavaka.feature.report.domain.ReportFilter;
import org.vvs.valimbavaka.feature.report.domain.ReportPeriod;
import org.vvs.valimbavaka.feature.report.domain.ReportShare;
import org.vvs.valimbavaka.feature.report.dto.ReportRangeRDto;
import org.vvs.valimbavaka.feature.report.service.ReportSalesService;
import org.vvs.valimbavaka.feature.sale.dto.ChannelSalesRDto;
import org.vvs.valimbavaka.feature.sale.service.ChannelDashboardService;
import org.vvs.valimbavaka.shared.dto.PageQuery;

@Service
@Transactional(readOnly = true)
public class RevenueSplitServiceImpl implements RevenueSplitService {

    private static final PageQuery ALL_RANGES = new PageQuery(1, 100, null, "code", null);
    private static final BigDecimal NOTHING = BigDecimal.valueOf(0, 2);
    private static final BigDecimal NO_SHARE = BigDecimal.valueOf(0, 1);

    private final ReportSalesService reportSalesService;
    private final ChannelDashboardService channelDashboardService;
    private final ReferentialService referentialService;
    private final Clock clock;

    RevenueSplitServiceImpl(
            ReportSalesService reportSalesService,
            ChannelDashboardService channelDashboardService,
            ReferentialService referentialService,
            Clock clock) {
        this.reportSalesService = reportSalesService;
        this.channelDashboardService = channelDashboardService;
        this.referentialService = referentialService;
        this.clock = clock;
    }

    @Override
    public RevenueSplitRDto getToday() {
        var today = LocalDate.now(clock.withZone(DashboardServiceImpl.BUSINESS_ZONE));
        var period = ReportPeriod.between(today, today);
        return new RevenueSplitRDto(today, getRanges(period), getChannels(period));
    }

    /** Ranges read in one query (« Sans gamme » included), then the active ranges that sold nothing. */
    @Override
    public List<RangeShareRDto> getRanges(ReportPeriod period) {
        var sold = reportSalesService
                .getRanges(new ReportFilter(period, null, null))
                .items();
        var soldIds = sold.stream().map(ReportRangeRDto::rangeId).toList();
        var idle = referentialService.getProductRanges(ALL_RANGES).items().stream()
                .filter(range -> !soldIds.contains(range.id()))
                .map(range -> new RangeShareRDto(range.id(), range.code(), range.label(), NOTHING, NO_SHARE));
        return Stream.concat(sold.stream().map(RevenueSplitServiceImpl::toRange), idle)
                .sorted(Comparator.comparing(RangeShareRDto::revenue).reversed().thenComparing(RangeShareRDto::label))
                .toList();
    }

    private static RangeShareRDto toRange(ReportRangeRDto range) {
        return new RangeShareRDto(range.rangeId(), range.code(), range.label(), range.revenue(), range.share());
    }

    /** The channel dashboard keeps its order (best turnover first), shares re-balanced to 100. */
    @Override
    public List<ChannelShareRDto> getChannels(ReportPeriod period) {
        var channels =
                channelDashboardService.getDashboard(period.from(), period.to()).channels();
        var revenues = channels.stream().map(ChannelSalesRDto::revenue).toList();
        var shares = ReportShare.distribute(revenues);
        return IntStream.range(0, channels.size())
                .mapToObj(i -> toChannel(channels.get(i), shares.get(i)))
                .toList();
    }

    private static ChannelShareRDto toChannel(ChannelSalesRDto channel, BigDecimal share) {
        return new ChannelShareRDto(channel.salesChannelId(), channel.salesChannelLabel(), channel.revenue(), share);
    }
}
