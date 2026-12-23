package org.vvs.valimbavaka.feature.dayclosing.service.impl;

import static org.vvs.valimbavaka.shared.excel.ExcelExporter.sheet;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.math.BigDecimal;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import java.util.stream.Stream;

import org.springframework.stereotype.Component;

import org.vvs.valimbavaka.feature.dayclosing.dto.ClosingCashRDto;
import org.vvs.valimbavaka.feature.dayclosing.dto.ClosingCashRowRDto;
import org.vvs.valimbavaka.feature.dayclosing.dto.ClosingInfoRowRDto;
import org.vvs.valimbavaka.feature.dayclosing.dto.ClosingSoldRowRDto;
import org.vvs.valimbavaka.feature.dayclosing.dto.ClosingStockRowRDto;
import org.vvs.valimbavaka.shared.excel.ExcelExporter;
import org.vvs.valimbavaka.shared.excel.PdfExporter;

/** Writes the closing of a day (JR-06) as an xlsx workbook with four sheets or as one PDF, built in memory. */
@Component
class ClosingFileWriter {

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final DateTimeFormatter DATE_TIME = DateTimeFormatter.ofPattern("dd/MM/yyyy 'à' HH:mm");
    private static final String SIGNATURE =
            "Compté par : ........................................     Signature : ........................................";

    private final ExcelExporter excelExporter;
    private final PdfExporter pdfExporter;

    ClosingFileWriter(ExcelExporter excelExporter, PdfExporter pdfExporter) {
        this.excelExporter = excelExporter;
        this.pdfExporter = pdfExporter;
    }

    byte[] xlsx(ClosingExportData data) {
        var out = new ByteArrayOutputStream();
        try {
            excelExporter.export(
                    out,
                    sheet(ClosingInfoRowRDto.class, "Clôture", info(data).stream()),
                    sheet(ClosingCashRowRDto.class, "Caisse", cash(data)),
                    sheet(ClosingStockRowRDto.class, "Stock", data.stock().stream()),
                    sheet(ClosingSoldRowRDto.class, "Articles vendus", sold(data)));
        } catch (IOException e) {
            throw new UncheckedIOException("Classeur de la clôture impossible", e);
        }
        return out.toByteArray();
    }

    byte[] pdf(ClosingExportData data) {
        var out = new ByteArrayOutputStream();
        // The first row repeats the title of the document
        var details = info(data).stream()
                .skip(1)
                .map(row -> row.label() + " : " + row.value())
                .toList();
        var title = "Clôture du " + DATE.format(data.businessDate()) + " · Caisse";
        try {
            pdfExporter.export(
                    out,
                    PdfExporter.report(title, ClosingCashRowRDto.class, cash(data))
                            .withDetails(details),
                    PdfExporter.report("Stock compté", ClosingStockRowRDto.class, data.stock().stream())
                            .withSummary(List.of(" ", SIGNATURE)),
                    PdfExporter.report("Articles vendus", ClosingSoldRowRDto.class, sold(data))
                            .withDetails(List.of(totalSold(data))));
        } catch (IOException e) {
            throw new UncheckedIOException("PDF de la clôture impossible", e);
        }
        return out.toByteArray();
    }

    private static List<ClosingInfoRowRDto> info(ClosingExportData data) {
        var closedAt = DATE_TIME.format(data.closedAt().atZone(DayClosingServiceImpl.BUSINESS_ZONE));
        var gaps = data.stock().stream().filter(row -> row.gap().signum() != 0).count();
        return List.of(
                new ClosingInfoRowRDto("Journée", DATE.format(data.businessDate())),
                new ClosingInfoRowRDto("Clôturée le", closedAt),
                new ClosingInfoRowRDto("Clôturée par", data.closedBy()),
                new ClosingInfoRowRDto(
                        "Ventes, remboursements déduits", amount(data.cash().salesTotal())),
                new ClosingInfoRowRDto("Dépenses internes", amount(data.cash().expensesTotal())),
                new ClosingInfoRowRDto(
                        "Net du jour (ventes - dépenses)", amount(data.cash().netTotal())),
                new ClosingInfoRowRDto("Prestations du salon", services(data.cash())),
                new ClosingInfoRowRDto(
                        "Lignes de stock avec écart",
                        "%d sur %d".formatted(gaps, data.stock().size())));
    }

    private static Stream<ClosingCashRowRDto> cash(ClosingExportData data) {
        return data.cash().locations().stream()
                .map(line -> new ClosingCashRowRDto(
                        line.label(),
                        line.openingFloat(),
                        line.cashExpenses(),
                        line.expected(),
                        line.counted(),
                        line.gap(),
                        line.floatLeft(),
                        line.otherMethods()));
    }

    private static Stream<ClosingSoldRowRDto> sold(ClosingExportData data) {
        return data.sales().articles().stream()
                .map(article -> new ClosingSoldRowRDto(
                        article.articleName(), article.articleCode(), article.quantity(), article.amount()));
    }

    private static String services(ClosingCashRDto cash) {
        return cash.servicesCount() == 0
                ? "aucune"
                : "%d · %s (hors caisse)".formatted(cash.servicesCount(), amount(cash.servicesTotal()));
    }

    private static String totalSold(ClosingExportData data) {
        var sales = data.sales();
        return "Total : %s article(s) · %s"
                .formatted(sales.quantity().stripTrailingZeros().toPlainString(), amount(sales.amount()));
    }

    // One instance per call: DecimalFormat is not thread-safe
    private static String amount(BigDecimal value) {
        var symbols = new DecimalFormatSymbols(Locale.ROOT);
        symbols.setGroupingSeparator(' ');
        symbols.setDecimalSeparator(',');
        return new DecimalFormat("#,##0.##", symbols).format(value) + " Ar";
    }
}
