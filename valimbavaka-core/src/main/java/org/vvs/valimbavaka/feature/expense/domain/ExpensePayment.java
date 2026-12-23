package org.vvs.valimbavaka.feature.expense.domain;

/** How an internal expense is paid (DEP-01): only {@link #CASH} leaves the till of the closing. */
public enum ExpensePayment {
    CASH("Espèces"),
    MVOLA("MVola"),
    ORANGE_MONEY("Orange Money"),
    CARD("Carte");

    private final String label;

    ExpensePayment(String label) {
        this.label = label;
    }

    /** Label shown in the journal and in the exports. */
    public String label() {
        return label;
    }
}
