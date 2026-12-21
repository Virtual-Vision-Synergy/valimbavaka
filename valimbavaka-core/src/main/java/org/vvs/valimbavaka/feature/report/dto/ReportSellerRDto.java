package org.vvs.valimbavaka.feature.report.dto;

import java.math.BigDecimal;
import java.util.UUID;

/** Net turnover and number of sales of one seller over a period (DSH-01). */
public record ReportSellerRDto(UUID sellerId, BigDecimal revenue, long salesCount) {}
