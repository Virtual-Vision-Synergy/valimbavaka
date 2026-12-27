package org.vvs.valimbavaka.shared.excel;

import java.awt.Color;
import java.io.Closeable;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;

import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.graphics.image.PDImageXObject;
import org.jspecify.annotations.Nullable;

/**
 * Met en page des tableaux sur des pages A4 paysage, aux couleurs de la marque : logo, titre et lignes d'information
 * en tête, en-tête du tableau répété sur chaque page, lignes alternées, ligne « Total », résumé et pied de page. Le
 * tableau occupe toute la largeur ; un texte trop long passe à la ligne. Un second tableau continue sous le premier.
 */
final class PdfTableWriter implements Closeable {

    private static final PDRectangle PAGE = new PDRectangle(PDRectangle.A4.getHeight(), PDRectangle.A4.getWidth());
    private static final float MARGIN = 36;
    private static final float WIDTH = PAGE.getWidth() - 2 * MARGIN;
    private static final float FOOTER_BASELINE = 20;
    private static final float LINE_HEIGHT = 11;
    private static final float DETAIL_HEIGHT = 14;
    private static final int MAX_DETAIL_LINES = 3;
    private static final float ROW_PADDING = 6;
    private static final float ROW_HEIGHT = LINE_HEIGHT + ROW_PADDING;
    private static final float TITLE_HEIGHT = 26;
    private static final float SECTION_HEIGHT = 20;
    private static final float DESCENT = 3;
    private static final float LOGO_HEIGHT = 58;
    private static final float LINE_WIDTH = 0.5f;
    private static final float ACCENT_WIDTH = 1.5f;
    private static final int MAX_LINES = 3;
    private static final String LOGO = "/export/logo.png";
    private static final String EMPTY_TABLE = "Aucune ligne à exporter.";

    private final PDDocument document;
    private final PdfText text;
    private @Nullable PDPageContentStream content;
    private float y;

    /** Un tableau mis en page : ses lignes et la largeur de chaque colonne. */
    private record Table(PdfRows rows, float[] widths) {}

    /** Aspect d'une ligne : police, couleur du texte et fond éventuel. */
    private record RowLook(
            PdfText.Style style, Color color, @Nullable Color background) {}

    PdfTableWriter(PDDocument document, PdfText text) {
        this.document = document;
        this.text = text;
    }

    /** Sur une nouvelle page, avec le logo, pour le premier tableau ; sinon à la suite du précédent. */
    void write(PdfExporter.Report<?> report, PdfRows rows) throws IOException {
        Table table = new Table(rows, PdfColumns.widths(text, rows, WIDTH));
        if (content == null) {
            writeHeading(report);
        } else {
            y -= DETAIL_HEIGHT;
            ensureSpace(SECTION_HEIGHT + report.details().size() * DETAIL_HEIGHT + 3 * ROW_HEIGHT);
            writeLine(report.title(), text.section(), ExportPalette.BRAND, SECTION_HEIGHT);
            writeDetails(report.details());
        }
        y -= ROW_PADDING;
        writeTable(table);
        y -= ROW_PADDING;
        writeSummary(report);
    }

    /** À appeler après le dernier tableau (ou une erreur) : la dernière page est encore ouverte. */
    @Override
    public void close() throws IOException {
        closeContent();
    }

    /** Second passage, une fois le nombre de pages connu. */
    void writeFooters(String title, String generatedAt) throws IOException {
        int total = document.getNumberOfPages();
        int number = 1;
        for (PDPage page : document.getPages()) {
            try (PDPageContentStream footer =
                    new PDPageContentStream(document, page, PDPageContentStream.AppendMode.APPEND, true)) {
                String label = "Généré le " + generatedAt + " · Page " + number + " / " + total;
                PdfText.Style style = text.regular();
                footer.setNonStrokingColor(ExportPalette.MUTED);
                PdfText.show(footer, style, text.sanitize(label), new PdfText.At(MARGIN, FOOTER_BASELINE));
                String name = text.fit(style, text.sanitize(title), WIDTH / 2);
                float x = MARGIN + WIDTH - text.width(style, name);
                PdfText.show(footer, style, name, new PdfText.At(x, FOOTER_BASELINE));
            }
            number++;
        }
    }

    private void writeHeading(PdfExporter.Report<?> report) throws IOException {
        newPage();
        float top = y;
        drawLogo(content(), top);
        writeLine(report.title(), text.title(), ExportPalette.BRAND, TITLE_HEIGHT);
        writeDetails(report.details());
        y = Math.min(y, top - LOGO_HEIGHT) - ROW_PADDING;
        strokeLine(content(), ExportPalette.ACCENT, ACCENT_WIDTH);
        y -= ROW_PADDING;
    }

    /** Le flux appartient à la page courante : il est fermé par {@link #closeContent()}, pas ici. */
    private void drawLogo(PDPageContentStream stream, float top) throws IOException {
        try (InputStream file = PdfTableWriter.class.getResourceAsStream(LOGO)) {
            if (file == null) {
                throw new IllegalStateException("Logo des exports introuvable : " + LOGO);
            }
            PDImageXObject logo = PDImageXObject.createFromByteArray(document, file.readAllBytes(), LOGO);
            float width = LOGO_HEIGHT * logo.getWidth() / logo.getHeight();
            stream.drawImage(logo, MARGIN + WIDTH - width, top - LOGO_HEIGHT, width, LOGO_HEIGHT);
        }
    }

    private void writeDetails(List<String> details) throws IOException {
        for (String detail : details) {
            for (String line : text.wrap(text.regular(), text.sanitize(detail), WIDTH, MAX_DETAIL_LINES)) {
                writeLine(line, text.regular(), ExportPalette.MUTED, DETAIL_HEIGHT);
            }
        }
    }

    private void writeSummary(PdfExporter.Report<?> report) throws IOException {
        for (String value : report.summary()) {
            ensureSpace(DETAIL_HEIGHT);
            String line = text.fit(text.bold(), text.sanitize(value), WIDTH);
            float shift = report.summaryOnRight() ? WIDTH - PdfColumns.CELL_PADDING - text.width(text.bold(), line) : 0;
            useColor(content(), ExportPalette.TEXT);
            PdfText.show(content(), text.bold(), line, new PdfText.At(MARGIN + shift, y - DETAIL_HEIGHT + DESCENT + 1));
            y -= DETAIL_HEIGHT;
        }
    }

    private void writeTable(Table table) throws IOException {
        ensureSpace(2 * ROW_HEIGHT);
        writeHeaderRow(table);
        List<List<String>> rows = table.rows().rows();
        if (rows.isEmpty()) {
            writeLine(EMPTY_TABLE, text.regular(), ExportPalette.MUTED, ROW_HEIGHT);
        }
        for (int i = 0; i < rows.size(); i++) {
            Color background = i % 2 == 0 ? null : ExportPalette.STRIPE;
            writeBodyRow(table, rows.get(i), new RowLook(text.regular(), ExportPalette.TEXT, background));
            strokeLine(content(), ExportPalette.LINE, LINE_WIDTH);
        }
        @Nullable List<String> total = table.rows().total();
        if (total != null) {
            strokeLine(content(), ExportPalette.BRAND, ACCENT_WIDTH);
            writeBodyRow(table, total, new RowLook(text.bold(), ExportPalette.BRAND, ExportPalette.TOTAL_BACKGROUND));
        }
    }

    private void writeHeaderRow(Table table) throws IOException {
        List<List<String>> cells = wrap(table, table.rows().headers(), text.bold(), true);
        writeCells(table, cells, new RowLook(text.bold(), ExportPalette.ON_BRAND, ExportPalette.BRAND));
    }

    private void writeBodyRow(Table table, List<String> row, RowLook look) throws IOException {
        List<List<String>> cells = wrap(table, row, look.style(), false);
        if (y - height(cells) < MARGIN) {
            newPage();
            writeHeaderRow(table);
        }
        writeCells(table, cells, look);
    }

    /** Un nombre ne passe jamais à la ligne : il serait coupé à l'espace des milliers. */
    private List<List<String>> wrap(Table table, List<String> row, PdfText.Style style, boolean header)
            throws IOException {
        List<List<String>> cells = new ArrayList<>(row.size());
        for (int i = 0; i < row.size(); i++) {
            int maxLines = header || !table.rows().rightAligned(i) ? MAX_LINES : 1;
            cells.add(text.wrap(style, row.get(i), table.widths()[i] - 2 * PdfColumns.CELL_PADDING, maxLines));
        }
        return cells;
    }

    private static float height(List<List<String>> cells) {
        int lines = cells.stream().mapToInt(List::size).max().orElse(1);
        return lines * LINE_HEIGHT + ROW_PADDING;
    }

    private void writeCells(Table table, List<List<String>> cells, RowLook look) throws IOException {
        float height = height(cells);
        fill(content(), look.background(), height);
        float x = MARGIN;
        for (int i = 0; i < cells.size(); i++) {
            float width = table.widths()[i];
            boolean right = table.rows().rightAligned(i);
            float baseline = y - ROW_PADDING / 2 - LINE_HEIGHT + DESCENT;
            for (String line : cells.get(i)) {
                useColor(content(), right && line.startsWith("-") ? ExportPalette.NEGATIVE : look.color());
                float start = right
                        ? x + width - PdfColumns.CELL_PADDING - text.width(look.style(), line)
                        : x + PdfColumns.CELL_PADDING;
                PdfText.show(content(), look.style(), line, new PdfText.At(start, baseline));
                baseline -= LINE_HEIGHT;
            }
            x += width;
        }
        y -= height;
    }

    /** Le flux appartient à la page courante : il est fermé par {@link #closeContent()}, pas ici. */
    private void fill(PDPageContentStream stream, @Nullable Color color, float height) throws IOException {
        if (color != null) {
            stream.setNonStrokingColor(color);
            stream.addRect(MARGIN, y - height, WIDTH, height);
            stream.fill();
        }
    }

    /** Couleur du texte et des fonds qui suivent ; le flux est fermé par {@link #closeContent()}. */
    private static void useColor(PDPageContentStream stream, Color color) throws IOException {
        stream.setNonStrokingColor(color);
    }

    /** Le flux appartient à la page courante : il est fermé par {@link #closeContent()}, pas ici. */
    private void strokeLine(PDPageContentStream stream, Color color, float thickness) throws IOException {
        stream.setStrokingColor(color);
        stream.setLineWidth(thickness);
        stream.moveTo(MARGIN, y);
        stream.lineTo(MARGIN + WIDTH, y);
        stream.stroke();
    }

    private void writeLine(String value, PdfText.Style style, Color color, float height) throws IOException {
        ensureSpace(height);
        String line = text.fit(style, text.sanitize(value), WIDTH);
        useColor(content(), color);
        PdfText.show(content(), style, line, new PdfText.At(MARGIN, y - height + DESCENT + 1));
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
}
