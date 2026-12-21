package org.vvs.valimbavaka.feature.report.repository;

import java.math.BigDecimal;
import java.util.UUID;

import org.jspecify.annotations.Nullable;

/** Net turnover and number of sales of one seller over a period (DSH-01); a seller who sold nothing has no row. */
public record SellerSales(UUID sellerId, @Nullable BigDecimal revenue, long salesCount) {}
