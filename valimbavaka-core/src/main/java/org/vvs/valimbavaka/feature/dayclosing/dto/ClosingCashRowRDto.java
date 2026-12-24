package org.vvs.valimbavaka.feature.dayclosing.dto;

import java.math.BigDecimal;

import org.jspecify.annotations.Nullable;

import org.vvs.valimbavaka.shared.excel.annotation.ExcelColumn;

/** Cash of one location in the closing export (JR-06), in ariary, as frozen by the lock. */
public record ClosingCashRowRDto(
        @ExcelColumn(header = "Emplacement", order = 1) String location,

        @ExcelColumn(header = "Fond du matin (Ar)", order = 2, format = "#,##0.00", total = "openingFloat") @Nullable
        BigDecimal openingFloat,

        @ExcelColumn(header = "Encaissé en espèces (Ar)", order = 3, format = "#,##0.00", total = "cashReceived")
        @Nullable
        BigDecimal cashReceived,

        @ExcelColumn(header = "Dépenses déduites (Ar)", order = 4, format = "#,##0.00", total = "cashExpenses")
        @Nullable
        BigDecimal cashExpenses,

        @ExcelColumn(header = "Décaissé (Ar)", order = 5, format = "#,##0.00", total = "withdrawals") @Nullable
        BigDecimal withdrawals,

        @ExcelColumn(header = "Espèces attendues (Ar)", order = 6, format = "#,##0.00", total = "expected") @Nullable
        BigDecimal expected,

        @ExcelColumn(header = "Espèces comptées (Ar)", order = 7, format = "#,##0.00", total = "counted") @Nullable
        BigDecimal counted,

        @ExcelColumn(header = "Écart (Ar)", order = 8, format = "#,##0.00", total = "gap") @Nullable
        BigDecimal gap,

        @ExcelColumn(header = "Fond de caisse gardé (Ar)", order = 9, format = "#,##0.00", total = "floatLeft")
        @Nullable
        BigDecimal floatLeft,

        @ExcelColumn(header = "À remettre (Ar)", order = 10, format = "#,##0.00", total = "toHandOver") @Nullable
        BigDecimal toHandOver,

        @ExcelColumn(header = "Mobile money et carte (Ar)", order = 11, format = "#,##0.00", total = "otherMethods")
        @Nullable
        BigDecimal otherMethods) {}
