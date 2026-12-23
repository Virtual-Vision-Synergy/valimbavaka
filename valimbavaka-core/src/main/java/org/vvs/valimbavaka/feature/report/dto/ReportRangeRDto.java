package org.vvs.valimbavaka.feature.report.dto;

import java.math.BigDecimal;
import java.util.UUID;

import org.jspecify.annotations.Nullable;

import org.vvs.valimbavaka.shared.excel.annotation.ExcelColumn;

/**
 * Turnover of one product range over a period (RPT-04): the net turnover of its articles and its share of the
 * turnover of all the ranges, in percent with one decimal (0.0 when negative). The articles without a range make one
 * entry « Sans gamme », without identifier nor code, so that the entries add up to the turnover of the period. The
 * fields marked {@code @ExcelColumn} are those of the export (RPT-06); the identifier stays out of the files.
 */
public record ReportRangeRDto(
        @Nullable UUID rangeId,

        @ExcelColumn(header = "Code", order = 1, width = 14) @Nullable
        String code,

        @ExcelColumn(header = "Gamme", order = 2, width = 30)
        String label,

        @ExcelColumn(header = "CA (Ar)", order = 3, format = "#,##0.00", width = 18, total = "revenue")
        BigDecimal revenue,

        @ExcelColumn(header = "Part (%)", order = 4, format = "0.0", width = 12)
        BigDecimal share) {}
