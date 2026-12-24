package org.vvs.valimbavaka.shared.excel;

import java.math.BigDecimal;
import java.util.List;

import org.jspecify.annotations.Nullable;

/**
 * Ligne « Total » d'un tableau : somme des colonnes qui déclarent {@code @ExcelColumn(total = …)}. Absente sous deux
 * lignes, où elle répéterait la seule valeur.
 */
final class ColumnTotals {

    static final String LABEL = "Total";

    private static final int MIN_ROWS = 2;

    private final List<ExcelColumnDefinition> columns;
    private final @Nullable BigDecimal[] sums;
    private int rows;

    ColumnTotals(List<ExcelColumnDefinition> columns) {
        this.columns = columns;
        this.sums = new @Nullable BigDecimal[columns.size()];
    }

    void add(Object item) {
        rows++;
        for (int i = 0; i < sums.length; i++) {
            @Nullable BigDecimal amount = columns.get(i).amountOf(item);
            if (amount != null) {
                @Nullable BigDecimal sum = sums[i];
                sums[i] = sum == null ? amount : sum.add(amount);
            }
        }
    }

    boolean isShown() {
        return rows >= MIN_ROWS && columns.stream().anyMatch(ExcelColumnDefinition::hasTotal);
    }

    /** Libellé dans la première colonne, somme dans les colonnes totalisées, {@code null} ailleurs. */
    @Nullable
    Object valueAt(int column) {
        return column == 0 && !columns.getFirst().hasTotal() ? LABEL : sums[column];
    }
}
