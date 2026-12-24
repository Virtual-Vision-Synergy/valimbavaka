package org.vvs.valimbavaka.feature.salonservice.domain;

/** How a salon service is paid (SRV-05): {@link #CASH} is part of the cash expected in the shop till at closing. */
public enum ServicePayment {
    CASH("Espèces"),
    MVOLA("MVola"),
    ORANGE_MONEY("Orange Money"),
    CARD("Carte");

    private final String label;

    ServicePayment(String label) {
        this.label = label;
    }

    /** Label shown in the journal. */
    public String label() {
        return label;
    }
}
