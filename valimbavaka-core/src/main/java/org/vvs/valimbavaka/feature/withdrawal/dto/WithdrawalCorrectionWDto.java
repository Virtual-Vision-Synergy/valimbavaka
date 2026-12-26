package org.vvs.valimbavaka.feature.withdrawal.dto;

import java.math.BigDecimal;

import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

/** Amount really received, typed wrong at the confirmation (DEP-05), and why it changes. */
public record WithdrawalCorrectionWDto(
        @NotNull(message = "Le montant reçu est obligatoire")
        @PositiveOrZero(message = "Le montant reçu ne peut pas être négatif")
        @Digits(integer = 13, fraction = 2, message = "Le montant accepte 13 chiffres et 2 décimales au maximum")
        BigDecimal received,

        @NotBlank(message = "Le motif est obligatoire")
        @Size(max = 200, message = "Le motif ne doit pas dépasser {max} caractères")
        String reason) {}
