package org.vvs.valimbavaka.feature.sale.repository;

import java.math.BigDecimal;
import java.util.UUID;

/** Net turnover (credit notes deducted) and number of sales of one sales channel over a period (VTE-08). */
public record ChannelSalesTotal(UUID salesChannelId, BigDecimal revenue, long salesCount) {}
