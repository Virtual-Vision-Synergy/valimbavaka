package org.vvs.valimbavaka.shared.excel;

import java.io.Closeable;
import java.io.IOException;
import java.util.Arrays;
import java.util.List;

import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.jspecify.annotations.Nullable;

/**
 * Met en page un tableau sur des pages A4 paysage : titre et lignes d'information en tête, en-tête du tableau
 * répété sur chaque page, résumé après la dernière ligne, puis pied « Généré le … · Page x / n » sur chaque page.
 * Les colonnes prennent la largeur de leur plus long texte (plafonnée) ; si la page est trop étroite,
 * les plus larges rétrécissent d'abord. Un second tableau continue sous le premier.
 */
final class PdfTableWriter implements Closeable {

    private static final PDRectangle PAGE = new PDRectangle(PDRectangle.A4.getHeight(), PDRectangle.A4.getWidth());
    private static final float MARGIN = 36;
    private static final float FOOTER_BASELINE = 20;
    private static final float ROW_HEIGHT = 14;
    private static final float TITLE_HEIGHT = 22;
    private static final float TEXT_OFFSET = 4;
    private static final float CELL_PADDING = 4;
    private static final float MAX_COLUMN_WIDTH = 220;
    private static final float HEADER_GREY = 0.9f;
    private static final float LINE_GREY = 0.75f;
    private static final float LINE_WIDTH = 0.5f;
    private static final String EMPTY_TABLE = "Aucune ligne à exporter.";

    private final PDDocument document;
    private final PdfText text;
    private @Nullable PDPageContentStream content;
    private float y;

    /** Un tableau mis en page : ses lignes et la largeur de chaque colonne. */
    private record Table(PdfRows rows, float[] widths) {

        float width() {
            float total = 0;
            for (float width : widths) {
                total += width;
            }
            return total;
        }
    }

    PdfTableWriter(PDDocument document, PdfText text) {
        this.document = document;
        this.text = text;
    }

    /** Sur une nouvelle page pour le premier tableau, sinon à la suite du précédent. */
    void write(PdfExporter.Report<?> report, PdfRows rows) throws IOException {
        Table table = new Table(rows, columnWidths(text, rows));
        if (content == null) {
            newPage();
        } else {
            y -= ROW_HEIGHT;
            ensureSpace(TITLE_HEIGHT + 3 * ROW_HEIGHT);
        }
        writeLine(report.title(), text.title(), TITLE_HEIGHT);
        for (String detail : report.details()) {
            writeLine(detail, text.regular(), ROW_HEIGHT);
        }
        y -= ROW_HEIGHT / 2;
        writeTable(table);
        y -= ROW_HEIGHT / 2;
        for (String line : report.summary()) {
            writeLine(line, text.bold(), ROW_HEIGHT);
        }
    }

    /** À appeler après le dernier tableau (ou une erreur) : la dernière page est encore ouverte. */
    @Override
    public void close() throws IOException {
        closeContent();
    }

    /** Second passage, une fois le nombre de pages connu. */
    void writeFooters(String generatedAt) throws IOException {
        int total = document.getNumberOfPages();
        int number = 1;
        for (PDPage page : document.getPages()) {
            try (PDPageContentStream footer =
                    new PDPageContentStream(document, page, PDPageContentStream.AppendMode.APPEND, true)) {
                String label = "Généré le " + generatedAt + " · Page " + number + " / " + total;
                PdfText.show(footer, text.regular(), text.sanitize(label), new PdfText.At(MARGIN, FOOTER_BASELINE));
            }
            number++;
        }
    }

    private void writeTable(Table table) throws IOException {
        ensureSpace(2 * ROW_HEIGHT);
        writeHeaderRow(table);
        if (table.rows().rows().isEmpty()) {
            writeLine(EMPTY_TABLE, text.regular(), ROW_HEIGHT);
        }
        for (List<String> row : table.rows().rows()) {
            if (y - ROW_HEIGHT < MARGIN) {
                newPage();
                writeHeaderRow(table);
            }
            writeCells(table, row, text.regular());
            strokeRowSeparator(content(), table.width());
        }
    }

    private void writeHeaderRow(Table table) throws IOException {
        fillHeaderBackground(content(), table.width());
        writeCells(table, table.rows().headers(), text.bold());
    }

    /** Le flux appartient à la page courante : il est fermé par {@link #closeContent()}, pas ici. */
    private void fillHeaderBackground(PDPageContentStream stream, float tableWidth) throws IOException {
        stream.setNonStrokingColor(HEADER_GREY, HEADER_GREY, HEADER_GREY);
        stream.addRect(MARGIN, y - ROW_HEIGHT, tableWidth, ROW_HEIGHT);
        stream.fill();
        stream.setNonStrokingColor(0f, 0f, 0f);
    }

    private void writeCells(Table table, List<String> cells, PdfText.Style style) throws IOException {
        float[] widths = table.widths();
        float x = MARGIN;
        float baseline = y - ROW_HEIGHT + TEXT_OFFSET;
        for (int i = 0; i < cells.size(); i++) {
            String cell = text.fit(style, cells.get(i), widths[i] - 2 * CELL_PADDING);
            float offset =
                    table.rows().rightAligned(i) ? widths[i] - CELL_PADDING - text.width(style, cell) : CELL_PADDING;
            PdfText.show(content(), style, cell, new PdfText.At(x + offset, baseline));
            x += widths[i];
        }
        y -= ROW_HEIGHT;
    }

    /** Le flux appartient à la page courante : il est fermé par {@link #closeContent()}, pas ici. */
    private void strokeRowSeparator(PDPageContentStream stream, float tableWidth) throws IOException {
        stream.setStrokingColor(LINE_GREY, LINE_GREY, LINE_GREY);
        stream.setLineWidth(LINE_WIDTH);
        stream.moveTo(MARGIN, y);
        stream.lineTo(MARGIN + tableWidth, y);
        stream.stroke();
    }

    private void writeLine(String value, PdfText.Style style, float height) throws IOException {
        ensureSpace(height);
        String line = text.fit(style, text.sanitize(value), PAGE.getWidth() - 2 * MARGIN);
        PdfText.show(content(), style, line, new PdfText.At(MARGIN, y - height + TEXT_OFFSET));
        y -= height;
    }

    private void ensureSpace(float height) throws IOException {
        if (y - height < MARGIN) {
            newPage();
        }
    }

    private void newPage() throws IOException {
        closeContent();
        PDPage page = new PDPage(PAGE);
        document.addPage(page);
        content = new PDPageContentStream(document, page);
        y = PAGE.getHeight() - MARGIN;
    }

    private PDPageContentStream content() {
        if (content == null) {
            throw new IllegalStateException("Aucune page ouverte");
        }
        return content;
    }

    private void closeContent() throws IOException {
        if (content != null) {
            content.close();
            content = null;
        }
    }

    private static float[] columnWidths(PdfText text, PdfRows rows) throws IOException {
        float[] widths = new float[rows.columnCount()];
        List<String> headers = rows.headers();
        for (int i = 0; i < widths.length; i++) {
            widths[i] = text.width(text.bold(), headers.get(i));
        }
        for (List<String> row : rows.rows()) {
            for (int i = 0; i < widths.length; i++) {
                widths[i] = Math.max(widths[i], text.width(text.regular(), row.get(i)));
            }
        }
        for (int i = 0; i < widths.length; i++) {
            // Arrondi au-dessus : sinon l'imprécision des flottants tronque le texte qui donne sa largeur à la colonne.
            widths[i] = Math.min((float) Math.ceil(widths[i]) + 2 * CELL_PADDING, MAX_COLUMN_WIDTH);
        }
        fitToPage(widths, PAGE.getWidth() - 2 * MARGIN);
        return widths;
    }

    /**
     * Trop large pour la page : seules les colonnes les plus larges rétrécissent, jusqu'à une même largeur. Un motif
     * long est coupé avant un montant ou un numéro de facture, qui doivent rester lisibles en entier.
     */
    static void fitToPage(float[] widths, float available) {
        float[] ascending = widths.clone();
        Arrays.sort(ascending);
        float remaining = available;
        for (int i = 0; i < ascending.length; i++) {
            float share = remaining / (ascending.length - i);
            if (ascending[i] > share) {
                capAt(widths, share);
                return;
            }
            remaining -= ascending[i];
        }
    }

    private static void capAt(float[] widths, float limit) {
        for (int i = 0; i < widths.length; i++) {
            widths[i] = Math.min(widths[i], limit);
        }
    }
}
