package org.vvs.valimbavaka.feature.dayclosing.dto;

import java.math.BigDecimal;
import java.util.UUID;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;

import org.jspecify.annotations.Nullable;

/**
 * Cash counted in one location; the expected amount and the gap are computed by the server. {@code floatLeft} is the
 * part that stays in the till for the next day: at most the counted amount, nothing when absent.
 */
public record ClosingCashCountWDto(
        @NotNull(message = "L'emplacement est obligatoire") UUID locationId,

        @NotNull(message = "Le montant compté est obligatoire")
        @DecimalMin(value = "0", message = "Le montant compté ne peut pas être négatif")
        @Digits(integer = 17, fraction = 2, message = "Le montant compté accepte 2 décimales au maximum")
        BigDecimal counted,

        @DecimalMin(value = "0", message = "Le fond laissé ne peut pas être négatif")
        @Digits(integer = 17, fraction = 2, message = "Le fond laissé accepte 2 décimales au maximum")
        @Nullable
        BigDecimal floatLeft) {}
