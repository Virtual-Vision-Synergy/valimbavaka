package org.vvs.valimbavaka.feature.expense.domain;

import org.vvs.valimbavaka.core.exception.ConflictException;

/** An expense is never deleted (JNL-02): a wrong one is cancelled, with a reason. */
public enum ExpenseStatus {
    VALIDATED("Validée"),
    CANCELLED("Annulée");

    private final String label;

    ExpenseStatus(String label) {
        this.label = label;
    }

    /** Label shown in the exports. */
    public String label() {
        return label;
    }

    void ensureCanCancel() {
        if (this != VALIDATED) {
            throw new ConflictException("Cette dépense est déjà annulée.");
        }
    }
}
