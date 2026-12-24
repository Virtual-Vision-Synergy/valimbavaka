package org.vvs.valimbavaka.feature.dayclosing.dto;

import org.jspecify.annotations.Nullable;

/**
 * Lead given by the other gaps of the same day and location (JR-09). {@code FORGOTTEN_SALE}: the till has exactly the
 * price of what is missing on the shelf. {@code SWAPPED}: another article has the opposite gap, one was probably
 * entered for the other. {@code article} names the other side, {@code null} for the cash.
 */
public record ClosingGapHintRDto(Type type, @Nullable String article) {

    /** Kind of lead. */
    public enum Type {
        FORGOTTEN_SALE,
        SWAPPED
    }
}
