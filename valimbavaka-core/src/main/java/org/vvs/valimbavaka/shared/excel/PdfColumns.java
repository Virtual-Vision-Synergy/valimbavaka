package org.vvs.valimbavaka.shared.excel;

import java.io.IOException;
import java.util.Arrays;
import java.util.List;

import org.jspecify.annotations.Nullable;

/** Largeurs des colonnes d'un tableau PDF : celle du plus long texte, puis le tableau remplit la page. */
final class PdfColumns {

    static final float CELL_PADDING = 5;

    private static final float MAX_COLUMN_WIDTH = 220;

    private PdfColumns() {}

    static float[] widths(PdfText text, PdfRows rows, float available) throws IOException {
        float[] widths = new float[rows.columnCount()];
        widen(widths, text, text.bold(), rows.headers());
        for (List<String> row : rows.rows()) {
            widen(widths, text, text.regular(), row);
        }
        @Nullable List<String> total = rows.total();
        if (total != null) {
            widen(widths, text, text.bold(), total);
        }
        for (int i = 0; i < widths.length; i++) {
            // Arrondi au-dessus : sinon l'imprécision des flottants tronque le texte qui donne sa largeur à la colonne.
            widths[i] = Math.min((float) Math.ceil(widths[i]) + 2 * CELL_PADDING, MAX_COLUMN_WIDTH);
        }
        fitToPage(widths, available);
        stretchToPage(widths, available);
        return widths;
    }

    /**
     * Trop large pour la page : seules les colonnes les plus larges rétrécissent, jusqu'à une même largeur. Un motif
     * long passe à la ligne avant qu'un montant ou un numéro de facture ne soit coupé.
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

    /** Plus étroit que la page : l'espace restant est partagé en proportion des largeurs. */
    static void stretchToPage(float[] widths, float available) {
        float total = sum(widths);
        if (total <= 0 || total >= available) {
            return;
        }
        for (int i = 0; i < widths.length; i++) {
            widths[i] *= available / total;
        }
    }

    static float sum(float[] widths) {
        float total = 0;
        for (float width : widths) {
            total += width;
        }
        return total;
    }

    private static void widen(float[] widths, PdfText text, PdfText.Style style, List<String> cells)
            throws IOException {
        for (int i = 0; i < widths.length; i++) {
            widths[i] = Math.max(widths[i], text.width(style, cells.get(i)));
        }
    }

    private static void capAt(float[] widths, float limit) {
        for (int i = 0; i < widths.length; i++) {
            widths[i] = Math.min(widths[i], limit);
        }
    }
}
