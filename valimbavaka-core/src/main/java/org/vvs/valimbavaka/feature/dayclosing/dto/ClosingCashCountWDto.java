package org.vvs.valimbavaka.feature.dayclosing.dto;

import java.math.BigDecimal;
import java.util.UUID;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;

/** Cash counted in one location; the expected amount and the gap are computed by the server. */
public record ClosingCashCountWDto(
        @NotNull(message = "L'emplacement est obligatoire") UUID locationId,

        @NotNull(message = "Le montant compté est obligatoire")
        @DecimalMin(value = "0", message = "Le montant compté ne peut pas être négatif")
        @Digits(integer = 17, fraction = 2, message = "Le montant compté accepte 2 décimales au maximum")
        BigDecimal counted) {}
