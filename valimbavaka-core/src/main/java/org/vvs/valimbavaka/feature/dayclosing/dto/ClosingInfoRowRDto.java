package org.vvs.valimbavaka.feature.dayclosing.dto;

import org.vvs.valimbavaka.shared.excel.annotation.ExcelColumn;

/** One line of the « Clôture » sheet of the closing export (JR-06): a label and its text. */
public record ClosingInfoRowRDto(
        @ExcelColumn(header = "Information", order = 1, width = 26)
        String label,

        @ExcelColumn(header = "Valeur", order = 2, width = 40)
        String value) {}
