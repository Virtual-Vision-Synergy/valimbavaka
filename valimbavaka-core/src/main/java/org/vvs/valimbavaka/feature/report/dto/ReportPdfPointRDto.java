package org.vvs.valimbavaka.feature.report.dto;

import java.math.BigDecimal;

import org.vvs.valimbavaka.shared.excel.annotation.ExcelColumn;

/** One line of the turnover table of the PDF export (RPT-06): a day, or a month for a yearly report. */
public record ReportPdfPointRDto(
        @ExcelColumn(header = "Période", order = 1, width = 14)
        String period,

        @ExcelColumn(header = "CA (Ar)", order = 2, format = "#,##0.00", width = 18, total = "revenue")
        BigDecimal revenue) {}
