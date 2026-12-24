package org.vvs.valimbavaka.feature.expense.domain;

/** What an internal expense pays for (DEP-01). */
public enum ExpenseCategory {
    MEAL("Repas"),
    TRANSPORT("Transport et logistique"),
    SUPPLIES("Fournitures"),
    MAINTENANCE("Entretien"),
    OTHER("Autre");

    private final String label;

    ExpenseCategory(String label) {
        this.label = label;
    }

    /** Label shown in the journal and in the exports. */
    public String label() {
        return label;
    }
}
