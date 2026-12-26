package org.vvs.valimbavaka.feature.dayclosing.dto;

import java.math.BigDecimal;
import java.util.UUID;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import org.jspecify.annotations.Nullable;

/**
 * Cash counted in one location, prepared cash included (DEP-04); the expected amount and the gap are computed by the
 * server. {@code note} explains a gap; it is ignored without one.
 */
public record ClosingCashCountWDto(
        @NotNull(message = "L'emplacement est obligatoire") UUID locationId,

        @NotNull(message = "Le montant compté est obligatoire")
        @DecimalMin(value = "0", message = "Le montant compté ne peut pas être négatif")
        @Digits(integer = 15, fraction = 2, message = "Le montant compté accepte 15 chiffres et 2 décimales au maximum")
        BigDecimal counted,

        @Size(max = 300, message = "L'explication accepte {max} caractères au maximum") @Nullable
        String note) {

    /** Note without spaces around, {@code null} when it says nothing. */
    public @Nullable String cleanNote() {
        return note == null || note.isBlank() ? null : note.strip();
    }
}
