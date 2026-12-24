package org.vvs.valimbavaka.feature.withdrawal.domain;

import org.vvs.valimbavaka.core.exception.ConflictException;

/** A withdrawal is never deleted (JNL-02): a wrong one is cancelled, with a reason. */
public enum WithdrawalStatus {
    VALIDATED("Validé"),
    CANCELLED("Annulé");

    private final String label;

    WithdrawalStatus(String label) {
        this.label = label;
    }

    /** Label shown in the exports. */
    public String label() {
        return label;
    }

    void ensureCanCancel() {
        if (this != VALIDATED) {
            throw new ConflictException("Ce décaissement est déjà annulé.");
        }
    }
}
