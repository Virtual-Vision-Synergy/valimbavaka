package org.vvs.valimbavaka.feature.dayclosing.dto;

import java.math.BigDecimal;
import java.util.UUID;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import org.jspecify.annotations.Nullable;

import org.vvs.valimbavaka.feature.dayclosing.domain.ClosingGapReason;

/**
 * Evening count of one article in one location (JR-05). Only what the user types: the theoretical quantity and the gap
 * are computed by the server. A gap can be saved without reason, not locked (JR-09); a user who counts blind writes a
 * note with the reason. Both are ignored without a gap, or before the gap was shown.
 */
public record ClosingCountWDto(
        @NotNull(message = "L'emplacement est obligatoire") UUID locationId,
        @NotNull(message = "L'article est obligatoire") UUID articleId,

        @NotNull(message = "La quantité comptée est obligatoire")
        @DecimalMin(value = "0", message = "La quantité comptée ne peut pas être négative")
        @Digits(integer = 9, fraction = 3, message = "La quantité comptée accepte 9 chiffres et 3 décimales au maximum")
        BigDecimal counted,

        @Nullable ClosingGapReason reason,

        @Size(max = 300, message = "L'explication accepte {max} caractères au maximum") @Nullable
        String note) {

    /** Without note. */
    public ClosingCountWDto(UUID locationId, UUID articleId, BigDecimal counted, @Nullable ClosingGapReason reason) {
        this(locationId, articleId, counted, reason, null);
    }

    /** Note without spaces around, {@code null} when it says nothing. */
    public @Nullable String cleanNote() {
        return note == null || note.isBlank() ? null : note.strip();
    }
}
