package org.vvs.valimbavaka.feature.expense.domain;

/**
 * What an internal expense pays for (DEP-01). {@link #WITHDRAWAL} pays for nothing: the cash is handed to the owner or
 * to the bank (DEP-02). It leaves the till like an expense, but never enters the total of the expenses nor the net.
 */
public enum ExpenseCategory {
    MEAL("Repas"),
    TRANSPORT("Transport et logistique"),
    SUPPLIES("Fournitures"),
    MAINTENANCE("Entretien"),
    OTHER("Autre"),
    WITHDRAWAL("Décaissement");

    private final String label;

    ExpenseCategory(String label) {
        this.label = label;
    }

    /** Label shown in the journal and in the exports. */
    public String label() {
        return label;
    }
}
