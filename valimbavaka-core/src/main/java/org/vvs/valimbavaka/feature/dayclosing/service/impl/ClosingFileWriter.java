package org.vvs.valimbavaka.feature.dayclosing.service.impl;

import static org.vvs.valimbavaka.shared.excel.ExcelExporter.sheet;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.math.BigDecimal;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.stream.Stream;

import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Component;

import org.vvs.valimbavaka.feature.dayclosing.dto.ClosingCashLineRDto;
import org.vvs.valimbavaka.feature.dayclosing.dto.ClosingCashRDto;
import org.vvs.valimbavaka.feature.dayclosing.dto.ClosingCashRowRDto;
import org.vvs.valimbavaka.feature.dayclosing.dto.ClosingInfoRowRDto;
import org.vvs.valimbavaka.feature.dayclosing.dto.ClosingSoldRowRDto;
import org.vvs.valimbavaka.feature.dayclosing.dto.ClosingStockRowRDto;
import org.vvs.valimbavaka.feature.sale.dto.SaleDaySummaryRDto;
import org.vvs.valimbavaka.feature.sale.dto.SoldArticleRDto;
import org.vvs.valimbavaka.shared.excel.ExcelExporter;
import org.vvs.valimbavaka.shared.excel.PdfExporter;
import org.vvs.valimbavaka.shared.text.FrenchNumbers;

/** Writes the closing of a day (JR-06) as an xlsx workbook with one sheet per part or as one PDF, built in memory. */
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
            var sheets = new ArrayList<ExcelExporter.Sheet<?>>(List.of(
                    sheet(ClosingInfoRowRDto.class, "Clôture", info(data).stream()),
                    sheet(ClosingCashRowRDto.class, "Caisse", cash(data)),
                    sheet(ClosingStockRowRDto.class, "Stock", data.stock().stream()),
                    sheet(
                            ClosingSoldRowRDto.class,
                            "Articles vendus",
                            articles(data.sales().articles()))));
            if (!data.sales().returnedArticles().isEmpty()) {
                sheets.add(sheet(
                        ClosingSoldRowRDto.class,
                        "Articles rendus",
                        articles(data.sales().returnedArticles())));
            }
            excelExporter.export(out, sheets.toArray(ExcelExporter.Sheet[]::new));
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
        var reports = new ArrayList<PdfExporter.Report<?>>(List.of(
                PdfExporter.report(title, ClosingCashRowRDto.class, cash(data)).withDetails(details),
                PdfExporter.report("Stock compté", ClosingStockRowRDto.class, data.stock().stream())
                        .withSummary(List.of(" ", SIGNATURE))));
        reports.addAll(soldReports(data.sales()));
        try {
            pdfExporter.export(out, reports.toArray(PdfExporter.Report[]::new));
        } catch (IOException e) {
            throw new UncheckedIOException("PDF de la clôture impossible", e);
        }
        return out.toByteArray();
    }

    private static List<ClosingInfoRowRDto> info(ClosingExportData data) {
        var closedAt = DATE_TIME.format(data.closedAt().atZone(DayClosingServiceImpl.BUSINESS_ZONE));
        var gaps = data.stock().stream().filter(row -> row.gap().signum() != 0).count();
        var rows = new ArrayList<ClosingInfoRowRDto>(List.of(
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
                        "%d sur %d".formatted(gaps, data.stock().size()))));
        data.cash().locations().forEach(line -> rows.addAll(remarks(line)));
        return rows;
    }

    /** What the table of the cash cannot say of a till: why it differs, and where the money put aside went. */
    private static List<ClosingInfoRowRDto> remarks(ClosingCashLineRDto line) {
        var remarks = new ArrayList<ClosingInfoRowRDto>();
        var carriedOver = line.carriedOver();
        if (carriedOver != null && carriedOver.signum() > 0) {
            var text = amount(carriedOver) + ", compris dans le fond du matin";
            remarks.add(new ClosingInfoRowRDto("Pas encore remis la veille, " + line.label(), text));
        }
        var gap = line.gap();
        if (gap != null && gap.signum() != 0) {
            var text = line.note() == null ? amount(gap) : amount(gap) + " · " + line.note();
            remarks.add(new ClosingInfoRowRDto("Écart de caisse, " + line.label(), text));
        }
        var preparation = line.preparation();
        if (preparation != null) {
            var status = preparation.status().label().toLowerCase(Locale.FRENCH);
            var text = "%s · %s · %s".formatted(preparation.number(), amount(preparation.amount()), status);
            remarks.add(new ClosingInfoRowRDto("Décaissement préparé, " + line.label(), text));
        }
        return remarks;
    }

    private static Stream<ClosingCashRowRDto> cash(ClosingExportData data) {
        return data.cash().locations().stream()
                .map(line -> new ClosingCashRowRDto(
                        line.label(),
                        line.openingFloat(),
                        line.cashReceived(),
                        line.cashExpenses(),
                        handedOver(line),
                        line.returned(),
                        line.expected(),
                        line.counted(),
                        line.gap(),
                        line.floatLeft(),
                        forTheOwner(line),
                        line.otherMethods()));
    }

    /** Cash taken out during the day, without the prepared cash put back, shown apart as on the screen. */
    private static @Nullable BigDecimal handedOver(ClosingCashLineRDto line) {
        var withdrawals = line.withdrawals();
        var returned = line.returned();
        return withdrawals == null || returned == null ? withdrawals : withdrawals.add(returned);
    }

    /** Prepared by the closing (DEP-04), or left to hand over by an older one (JR-12). */
    private static @Nullable BigDecimal forTheOwner(ClosingCashLineRDto line) {
        var prepared = line.prepared();
        var left = line.toHandOver();
        return prepared == null || left == null ? null : prepared.add(left);
    }

    /** What was sold that day and, when a credit note gave back a sale of an earlier day, what came back (VTE-12). */
    private static List<PdfExporter.Report<?>> soldReports(SaleDaySummaryRDto sales) {
        var sold = PdfExporter.report("Articles vendus", ClosingSoldRowRDto.class, articles(sales.articles()))
                .withDetails(List.of(total(sales.quantity(), sales.amount())));
        if (sales.returnedArticles().isEmpty()) {
            return List.of(sold);
        }
        var returned = PdfExporter.report(
                        "Articles rendus, vendus un autre jour",
                        ClosingSoldRowRDto.class,
                        articles(sales.returnedArticles()))
                .withDetails(List.of(
                        total(sales.returnedQuantity(), sales.returnedAmount()),
                        "Ventes du jour moins les retours : " + amount(sales.netAmount())));
        return List.of(sold, returned);
    }

    private static Stream<ClosingSoldRowRDto> articles(List<SoldArticleRDto> articles) {
        return articles.stream()
                .map(article -> new ClosingSoldRowRDto(
                        article.articleName(), article.articleCode(), article.quantity(), article.amount()));
    }

    /** Apart from the sales, but paid at the shop (SRV-05): their money is in the table of the cash. */
    private static String services(ClosingCashRDto cash) {
        return cash.servicesCount() == 0
                ? "aucune"
                : "%d · %s (en plus des ventes, comprises dans les encaissements)"
                        .formatted(cash.servicesCount(), amount(cash.servicesTotal()));
    }

    private static String total(BigDecimal quantity, BigDecimal amount) {
        return "Total : %s article(s) · %s".formatted(FrenchNumbers.number(quantity), amount(amount));
    }

    private static String amount(BigDecimal value) {
        return FrenchNumbers.ariary(value);
    }
}
