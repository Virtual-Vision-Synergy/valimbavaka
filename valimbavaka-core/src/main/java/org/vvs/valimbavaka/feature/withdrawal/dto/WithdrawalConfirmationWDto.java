package org.vvs.valimbavaka.feature.withdrawal.dto;

import java.math.BigDecimal;

import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

/** Cash of a prepared withdrawal really received (DEP-04), and by whom. */
public record WithdrawalConfirmationWDto(
        @NotNull(message = "Le montant reçu est obligatoire")
        @PositiveOrZero(message = "Le montant reçu ne peut pas être négatif")
        @Digits(integer = 13, fraction = 2, message = "Le montant accepte 13 chiffres et 2 décimales au maximum")
        BigDecimal received,

        @NotBlank(message = "Dites à qui l'argent est remis")
        @Size(max = 100, message = "Le nom ne doit pas dépasser {max} caractères")
        String beneficiary) {}
