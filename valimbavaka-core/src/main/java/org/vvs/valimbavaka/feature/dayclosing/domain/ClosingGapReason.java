package org.vvs.valimbavaka.feature.dayclosing.domain;

import java.math.BigDecimal;
import java.util.Set;

/** Why the counted quantity differs from the theoretical one (JR-05). */
public enum ClosingGapReason {
    BREAKAGE("Casse"),
    LOSS("Vol ou perte"),
    /** Kept for the administrator (JR-09): it explains nothing by itself. */
    ENTRY_ERROR("Erreur de saisie"),
    /** Kept for the administrator too, who alone offers a product. */
    SAMPLE("Échantillon"),
    OTHER("Autre");

    private static final Set<ClosingGapReason> MISSING = Set.of(BREAKAGE, LOSS);

    private final String label;

    ClosingGapReason(String label) {
        this.label = label;
    }

    /** French name, for the journal and the files. */
    public String label() {
        return label;
    }

    /**
     * True when a seller may give it (JR-11): a missing article is broken, stolen or lost. One too many is none of
     * these: {@link #OTHER}, which the administrator approves.
     *
     * @param gap counted minus expected, not zero
     */
    public boolean isForSeller(BigDecimal gap) {
        return gap.signum() < 0 ? MISSING.contains(this) : this == OTHER;
    }
}
