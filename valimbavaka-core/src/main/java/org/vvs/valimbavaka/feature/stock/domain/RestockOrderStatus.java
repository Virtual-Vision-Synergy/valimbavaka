package org.vvs.valimbavaka.feature.stock.domain;

/**
 * Lifecycle of a restock order: generated {@code PENDING} (STK-05), {@code RECEIVED} once delivered (STK-06), and
 * {@code PENDING} again when its receipt is reversed (STK-07).
 */
public enum RestockOrderStatus {
    PENDING,
    RECEIVED
}
