package org.vvs.valimbavaka.feature.dayoverview.dto;

import java.math.BigDecimal;
import java.util.List;

import org.vvs.valimbavaka.feature.sale.dto.ChannelSalesRDto;

/** Sales of the day: net turnover (credit notes of the day taken off, cancelled sales left out), count and channels. */
public record DaySalesRDto(BigDecimal revenue, long count, List<ChannelSalesRDto> channels) {}
