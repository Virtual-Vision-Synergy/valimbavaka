package org.vvs.valimbavaka.feature.dashboard.service;

import java.util.List;

import org.vvs.valimbavaka.feature.dashboard.dto.ChannelShareRDto;
import org.vvs.valimbavaka.feature.dashboard.dto.RangeShareRDto;
import org.vvs.valimbavaka.feature.dashboard.dto.RevenueSplitRDto;
import org.vvs.valimbavaka.feature.report.domain.ReportPeriod;

/**
 * Turnover by product range and by sales channel, of the day (DSH-04) or of a period (DSH-05). Like
 * {@link DashboardService}, it computes no turnover of its own: ranges come from the sales report, channels from the
 * channel dashboard.
 */
public interface RevenueSplitService {

    /** Split of today (Madagascar time, Indian/Antananarivo): net turnover, 0 for a range without sale. */
    RevenueSplitRDto getToday();

    /** Net turnover of each range over the period (« Sans gamme » included), 0 for an active range without sale. */
    List<RangeShareRDto> getRanges(ReportPeriod period);

    /** Net turnover of each channel over the period, best first, shares adding up to 100.0. */
    List<ChannelShareRDto> getChannels(ReportPeriod period);
}
