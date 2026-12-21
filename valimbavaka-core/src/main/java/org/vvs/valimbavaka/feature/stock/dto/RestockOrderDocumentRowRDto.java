package org.vvs.valimbavaka.feature.stock.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

import org.jspecify.annotations.Nullable;

import org.vvs.valimbavaka.shared.excel.annotation.ExcelColumn;

/** Line printed on a restock order or on its draft (STK-05). */
public record RestockOrderDocumentRowRDto(
        @ExcelColumn(header = "N°", order = 1) int lineNumber,
        @ExcelColumn(header = "Code", order = 2) String code,
        @ExcelColumn(header = "Article", order = 3) String name,
        @ExcelColumn(header = "Unité", order = 4) String unit,

        @ExcelColumn(header = "Stock", order = 5, format = "#,##0.###")
        BigDecimal stock,

        @ExcelColumn(header = "Seuil", order = 6, format = "#,##0.###")
        BigDecimal threshold,

        @ExcelColumn(header = "À commander", order = 7, format = "#,##0.###")
        BigDecimal quantity,

        @ExcelColumn(header = "Fournisseur", order = 8) String supplier,

        @ExcelColumn(header = "Délai (jours)", order = 9) @Nullable
        Integer leadTimeDays,

        @ExcelColumn(header = "Livraison prévue", order = 10) @Nullable
        LocalDate expectedDelivery) {}
