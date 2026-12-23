package org.vvs.valimbavaka.shared.excel;

import java.io.IOException;
import java.io.OutputStream;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Stream;

import org.apache.pdfbox.pdmodel.PDDocument;
import org.springframework.stereotype.Component;

import org.vvs.valimbavaka.shared.excel.config.ExcelProperties;

/**
 * Écrit un PDF tabulaire (A4 paysage) à partir des mêmes champs {@code @ExcelColumn} que l'export xlsx, au plus
 * {@code vvs.excel.max-rows} lignes. Le document est construit en mémoire puis écrit d'un bloc : une erreur
 * (plafond dépassé, expression invalide) n'envoie aucun octet. Le flux fourni est consommé mais pas fermé.
 */
@Component
public class PdfExporter {

    private static final DateTimeFormatter GENERATED_AT = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    private final ExcelProperties properties;
    private final Clock clock;
    private final Map<Class<?>, List<ExcelColumnDefinition>> columnsByType = new ConcurrentHashMap<>();

    public PdfExporter(ExcelProperties properties, Clock clock) {
        this.properties = properties;
        this.clock = clock;
    }

    /**
     * Un document : titre, lignes d'information sous le titre (client, période, filtres…), tableau du type
     * {@code type} (colonnes {@code @ExcelColumn}), puis lignes de résumé après le tableau (totaux…).
     */
    public record Report<T>(
            String title,
            List<String> details,
            Class<T> type,
            Stream<T> data,
            List<String> summary,
            boolean summaryOnRight) {

        public Report {
            details = List.copyOf(details);
            summary = List.copyOf(summary);
        }

        public Report<T> withDetails(List<String> lines) {
            return new Report<>(title, lines, type, data, summary, summaryOnRight);
        }

        public Report<T> withSummary(List<String> lines) {
            return new Report<>(title, details, type, data, lines, false);
        }

        /** Résumé aligné à droite, sous la colonne des montants (totaux d'une facture). */
        public Report<T> withTotals(List<String> lines) {
            return new Report<>(title, details, type, data, lines, true);
        }
    }

    public static <T> Report<T> report(String title, Class<T> type, Stream<T> data) {
        return new Report<>(title, List.of(), type, data, List.of(), false);
    }

    public <T> void export(Class<T> type, String title, Stream<T> data, OutputStream out) throws IOException {
        export(report(title, type, data), out);
    }

    public void export(Report<?> report, OutputStream out) throws IOException {
        export(out, report);
    }

    /** Un seul document avec un tableau par {@link Report}, l'un sous l'autre dans l'ordre fourni. */
    public void export(OutputStream out, Report<?>... reports) throws IOException {
        PdfText text = new PdfText();
        List<PdfRows> tables = new ArrayList<>();
        for (Report<?> report : reports) {
            tables.add(readRows(report, text));
        }
        try (PDDocument document = new PDDocument()) {
            document.getDocumentInformation().setTitle(reports[0].title());
            PdfTableWriter writer = new PdfTableWriter(document, text);
            try (writer) {
                for (int i = 0; i < reports.length; i++) {
                    writer.write(reports[i], tables.get(i));
                }
            }
            writer.writeFooters(
                    reports[0].title(),
                    GENERATED_AT.format(LocalDateTime.ofInstant(clock.instant(), properties.timeZone())));
            document.save(out);
        }
    }

    private PdfRows readRows(Report<?> report, PdfText text) {
        List<ExcelColumnDefinition> columns = columnsByType.computeIfAbsent(report.type(), ExcelColumnDefinition::scan);
        PdfRows rows = new PdfRows(columns, new PdfCellFormatter(properties.timeZone()), text, properties.maxRows());
        report.data().forEachOrdered(rows::add);
        return rows;
    }
}
