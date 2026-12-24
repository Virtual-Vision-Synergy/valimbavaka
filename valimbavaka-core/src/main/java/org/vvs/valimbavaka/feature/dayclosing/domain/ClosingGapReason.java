package org.vvs.valimbavaka.feature.dayclosing.domain;

import java.util.Set;

/** Why the counted quantity differs from the theoretical one (JR-05). */
public enum ClosingGapReason {
    BREAKAGE("Casse"),
    LOSS("Vol ou perte"),
    /** Kept for the administrator (JR-09): it explains nothing by itself. */
    ENTRY_ERROR("Erreur de saisie"),
    /** Kept for the administrator too: only he offers a product. */
    SAMPLE("Échantillon"),
    OTHER("Autre");

    private static final Set<ClosingGapReason> SELLER_REASONS = Set.of(BREAKAGE, LOSS, OTHER);

    private final String label;

    ClosingGapReason(String label) {
        this.label = label;
    }

    /** French name, for the journal and the files. */
    public String label() {
        return label;
    }

    /** True when a seller who counts blind may give it; {@link #OTHER} then waits for the administrator. */
    public boolean isForSeller() {
        return SELLER_REASONS.contains(this);
    }
}
