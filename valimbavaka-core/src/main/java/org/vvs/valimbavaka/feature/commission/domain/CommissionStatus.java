package org.vvs.valimbavaka.feature.commission.domain;

/**
 * Life of a commission: computed with its operation (COM-02), validated by the administrator before payout (COM-03),
 * or cancelled with its operation (cancelled sale). A validated commission whose sale is cancelled afterwards becomes
 * {@code CANCELLED} and keeps its validation date, so that the payout can be corrected (COM-08).
 */
public enum CommissionStatus {
    CALCULATED("À valider"),
    VALIDATED("Validée"),
    CANCELLED("Annulée");

    private final String label;

    CommissionStatus(String label) {
        this.label = label;
    }

    /** French label printed in the exported files (COM-05). */
    public String label() {
        return label;
    }
}
