package org.vvs.valimbavaka.feature.dayclosing.domain;

/** Why the counted quantity differs from the theoretical one (JR-05). */
public enum ClosingGapReason {
    BREAKAGE("Casse"),
    LOSS("Perte"),
    /** Kept for the administrator (JR-09): it explains nothing by itself. */
    ENTRY_ERROR("Erreur de saisie"),
    SAMPLE("Échantillon"),
    OTHER("Autre");

    private final String label;

    ClosingGapReason(String label) {
        this.label = label;
    }

    /** French name, for the journal and the files. */
    public String label() {
        return label;
    }
}
