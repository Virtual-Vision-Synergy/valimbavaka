package org.vvs.valimbavaka.feature.report.dto;

import java.math.BigDecimal;

/**
 * Sales indicators of a period (RPT-01): net turnover (credit notes deducted, so it may be negative), number of sales
 * and average basket (turnover / number of sales, 0 when there is no sale or the turnover is negative). Shared by the
 * later reports, which return it for other periods (RPT-02).
 */
public record ReportSalesRDto(BigDecimal revenue, long salesCount, BigDecimal averageBasket) {}
