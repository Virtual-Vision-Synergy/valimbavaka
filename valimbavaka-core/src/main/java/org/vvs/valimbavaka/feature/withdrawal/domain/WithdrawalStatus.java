package org.vvs.valimbavaka.feature.withdrawal.domain;

import java.util.Locale;

import org.vvs.valimbavaka.core.exception.ConflictException;

/**
 * A withdrawal is never deleted (JNL-02): a wrong one is cancelled, with a reason. {@link #PREPARED} is the cash that a
 * closing took out of the till, waiting for the administrator to say how much was received (DEP-04).
 */
public enum WithdrawalStatus {
    PREPARED("Préparé"),
    VALIDATED("Effectué"),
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
        if (this == CANCELLED) {
            throw new ConflictException("Ce décaissement est déjà annulé.");
        }
    }

    /** Only an amount already confirmed is corrected (DEP-05). */
    void ensureCanCorrect() {
        if (this != VALIDATED) {
            throw new ConflictException(
                    this == PREPARED
                            ? "Ce décaissement n'est pas encore confirmé."
                            : "Ce décaissement est annulé : son montant ne se corrige plus.");
        }
    }

    void ensureCanConfirm() {
        if (this != PREPARED) {
            throw new ConflictException("Ce décaissement est déjà %s.".formatted(label.toLowerCase(Locale.FRENCH)));
        }
    }
}
