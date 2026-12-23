package org.vvs.valimbavaka.feature.dayclosing.dto;

import java.math.BigDecimal;

import org.jspecify.annotations.Nullable;

import org.vvs.valimbavaka.shared.excel.annotation.ExcelColumn;

/** One article sold on the day in the closing export (JR-06): amount after discount, cancelled sales left out. */
public record ClosingSoldRowRDto(
        @ExcelColumn(header = "Article", order = 1, width = 40) @Nullable
        String article,

        @ExcelColumn(header = "Référence", order = 2, width = 12) @Nullable
        String reference,

        @ExcelColumn(header = "Quantité", order = 3, width = 12)
        BigDecimal quantity,

        @ExcelColumn(header = "Montant (Ar)", order = 4, format = "#,##0.00", total = "amount")
        BigDecimal amount) {}
