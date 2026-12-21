package org.vvs.valimbavaka.feature.sale.dto;

import java.math.BigDecimal;
import java.util.UUID;

import org.jspecify.annotations.Nullable;

/**
 * One channel of the dashboard (VTE-08): net turnover (negative when the credit notes exceed the sales), number of
 * sales and share of the turnover in percent, one decimal, 0 without turnover or for a channel in the red. The label
 * is {@code null} for a channel deactivated since.
 */
public record ChannelSalesRDto(
        UUID salesChannelId,
        @Nullable String salesChannelLabel,
        BigDecimal revenue,
        long salesCount,
        BigDecimal revenueSharePercent) {}
