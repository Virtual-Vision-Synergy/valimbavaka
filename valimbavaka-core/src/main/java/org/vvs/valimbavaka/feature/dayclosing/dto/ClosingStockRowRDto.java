package org.vvs.valimbavaka.feature.dayclosing.dto;

import java.math.BigDecimal;

import org.jspecify.annotations.Nullable;

import org.vvs.valimbavaka.shared.excel.annotation.ExcelColumn;

/** Evening count of one article in one location in the closing export (JR-06), as frozen by the lock. */
public record ClosingStockRowRDto(
        @ExcelColumn(header = "Emplacement", order = 1, width = 16)
        String location,

        @ExcelColumn(header = "Article", order = 2, width = 40)
        String article,

        @ExcelColumn(header = "Référence", order = 3, width = 12)
        String reference,

        @ExcelColumn(header = "Attendu", order = 4, width = 12)
        BigDecimal expected,

        @ExcelColumn(header = "Compté", order = 5, width = 12)
        BigDecimal counted,

        @ExcelColumn(header = "Écart", order = 6, width = 12)
        BigDecimal gap,

        @ExcelColumn(header = "Motif", order = 7) @Nullable String reason) {}
