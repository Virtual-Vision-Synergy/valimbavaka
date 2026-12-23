package org.vvs.valimbavaka.shared.excel;

import java.util.List;

import org.apache.poi.hssf.usermodel.HeaderFooter;
import org.apache.poi.ss.usermodel.PrintSetup;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.util.CellRangeAddress;
import org.apache.poi.xssf.streaming.SXSSFSheet;

import org.vvs.valimbavaka.shared.excel.config.ExcelProperties;
import org.vvs.valimbavaka.shared.excel.exception.ExcelRowLimitExceededException;

/** Remplit un onglet ligne par ligne, dans la limite de {@code maxRows}, et mesure chaque colonne. */
final class ExcelSheetWriter {

    private static final int CHARACTER_WIDTH = 256;
    private static final int FILTER_BUTTON = 3;
    private static final float HEADER_HEIGHT = 22;

    private final SXSSFSheet sheet;
    private final List<ExcelColumnDefinition> columns;
    private final ExcelCellWriter cellWriter;
    private final ExcelProperties properties;
    private final int[] maxLengths;
    private final ColumnTotals totals;
    private int nextRow;

    ExcelSheetWriter(
            SXSSFSheet sheet,
            List<ExcelColumnDefinition> columns,
            ExcelCellWriter cellWriter,
            ExcelProperties properties) {
        this.sheet = sheet;
        this.columns = columns;
        this.cellWriter = cellWriter;
        this.properties = properties;
        this.maxLengths = new int[columns.size()];
        this.totals = new ColumnTotals(columns);
    }

    void writeHeader() {
        Row row = sheet.createRow(nextRow++);
        row.setHeightInPoints(HEADER_HEIGHT);
        for (int i = 0; i < columns.size(); i++) {
            String header = columns.get(i).header();
            maxLengths[i] = header.length() + FILTER_BUTTON;
            cellWriter.writeHeader(row.createCell(i), header, columns.get(i).format());
        }
    }

    /** Refuse la ligne au-delà du plafond : rien n'a encore été envoyé au client, qui reçoit un 422. */
    void writeRow(Object item) {
        if (nextRow > properties.maxRows()) {
            throw new ExcelRowLimitExceededException(properties.maxRows());
        }
        Row row = sheet.createRow(nextRow++);
        for (int i = 0; i < columns.size(); i++) {
            ExcelColumnDefinition column = columns.get(i);
            int length = cellWriter.write(row.createCell(i), column.valueOf(item), column.format());
            maxLengths[i] = Math.max(maxLengths[i], length);
        }
        totals.add(item);
    }

    /** Après les lignes : le filtre s'arrête avant la ligne « Total », qu'un tri ne doit pas déplacer. */
    void finish() {
        int lastRow = nextRow - 1;
        if (!columns.isEmpty()) {
            sheet.setAutoFilter(new CellRangeAddress(0, lastRow, 0, columns.size() - 1));
        }
        writeTotals();
        applyColumnWidths();
        sheet.createFreezePane(0, 1);
        applyPrintSetup();
    }

    private void writeTotals() {
        if (!totals.isShown()) {
            return;
        }
        Row row = sheet.createRow(nextRow++);
        for (int i = 0; i < columns.size(); i++) {
            int length = cellWriter.writeTotal(
                    row.createCell(i), totals.valueAt(i), columns.get(i).format());
            maxLengths[i] = Math.max(maxLengths[i], length);
        }
    }

    /** À l'impression : paysage, toutes les colonnes sur la largeur d'une page, en-tête répété, pages numérotées. */
    private void applyPrintSetup() {
        sheet.setRepeatingRows(CellRangeAddress.valueOf("1:1"));
        sheet.setFitToPage(true);
        PrintSetup print = sheet.getPrintSetup();
        print.setPaperSize(PrintSetup.A4_PAPERSIZE);
        print.setLandscape(true);
        print.setFitWidth((short) 1);
        print.setFitHeight((short) 0);
        sheet.getHeader().setLeft(sheet.getSheetName());
        sheet.getFooter().setRight("Page " + HeaderFooter.page() + " / " + HeaderFooter.numPages());
    }

    /**
     * Après les lignes (le {@code <cols>} n'est écrit qu'à la fin) : la largeur de l'annotation est un
     * minimum, la plus longue valeur plus la marge l'emporte, dans la limite du plafond configuré.
     */
    private void applyColumnWidths() {
        ExcelProperties.Column widths = properties.column();
        for (int i = 0; i < columns.size(); i++) {
            int characters = Math.max(columns.get(i).width(), maxLengths[i] + widths.padding());
            sheet.setColumnWidth(i, Math.min(characters, widths.maxWidth()) * CHARACTER_WIDTH);
        }
    }
}
