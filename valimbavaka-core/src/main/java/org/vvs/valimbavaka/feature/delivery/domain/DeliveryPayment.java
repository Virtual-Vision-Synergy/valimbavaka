package org.vvs.valimbavaka.feature.delivery.domain;

/**
 * How the customer paid at the door, as told by the driver (LIV-09). Cash is what the driver hands over to the shop;
 * the mobile money is already on the account of the shop.
 */
public enum DeliveryPayment {
    CASH("Espèces"),
    MVOLA("MVola"),
    ORANGE_MONEY("Orange Money");

    private final String label;

    DeliveryPayment(String label) {
        this.label = label;
    }

    /** French label used in the journal. */
    public String label() {
        return label;
    }
}
