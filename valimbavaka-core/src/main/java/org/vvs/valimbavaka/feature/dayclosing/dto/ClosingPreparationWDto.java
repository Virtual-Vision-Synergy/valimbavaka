package org.vvs.valimbavaka.feature.dayclosing.dto;

import java.math.BigDecimal;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

/** Cash to put aside for the owner (DEP-04), with the count of the till it comes from: both are saved, or none is. */
public record ClosingPreparationWDto(
        @NotNull(message = "Le comptage de la caisse est obligatoire") @Valid
        ClosingCashCountWDto count,

        @NotNull(message = "Le montant à remettre est obligatoire")
        @Positive(message = "Le montant à remettre doit être supérieur à 0")
        @Digits(integer = 13, fraction = 2, message = "Le montant accepte 13 chiffres et 2 décimales au maximum")
        BigDecimal amount) {}
