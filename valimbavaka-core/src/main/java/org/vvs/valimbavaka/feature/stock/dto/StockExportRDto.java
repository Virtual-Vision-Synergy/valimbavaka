package org.vvs.valimbavaka.feature.stock.dto;

import java.math.BigDecimal;

import org.jspecify.annotations.Nullable;

import org.vvs.valimbavaka.security.json.PurchaseCost;
import org.vvs.valimbavaka.shared.excel.annotation.ExcelColumn;

/**
 * One article of the stock report (xlsx and PDF): quantity per location, total, threshold and value at purchase cost
 * ({@code null}, an empty cell, for an article without cost).
 */
public record StockExportRDto(
        @ExcelColumn(header = "Code", order = 1, width = 12) String code,

        @ExcelColumn(header = "Article", order = 2, width = 30)
        String name,

        @ExcelColumn(header = "Unité", order = 3, width = 8) String unit,

        @ExcelColumn(header = "Entrepôt", order = 4, format = "#,##0.###", width = 12)
        BigDecimal warehouse,

        @ExcelColumn(header = "Boutique", order = 5, format = "#,##0.###", width = 12)
        BigDecimal store,

        @ExcelColumn(header = "Livraison", order = 6, format = "#,##0.###", width = 12)
        BigDecimal delivery,

        @ExcelColumn(header = "Salon", order = 7, format = "#,##0.###", width = 12)
        BigDecimal tradeShow,

        @ExcelColumn(header = "Total", order = 8, format = "#,##0.###", width = 12)
        BigDecimal total,

        @ExcelColumn(header = "Seuil minimum", order = 9, format = "#,##0.###", width = 14)
        BigDecimal threshold,

        @ExcelColumn(header = "Valeur (Ar)", order = 10, format = "#,##0.00", width = 16, total = "value")
        @PurchaseCost
        @Nullable
        BigDecimal value) {}
