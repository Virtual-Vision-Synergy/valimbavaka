package org.vvs.valimbavaka.feature.withdrawal.dto;

import java.math.BigDecimal;
import java.util.UUID;

import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import org.jspecify.annotations.Nullable;

/** New withdrawal (DEP-02), in cash; its number, day, author and status are set by the server. */
public record WithdrawalWDto(
        @NotNull(message = "Le montant est obligatoire")
        @Positive(message = "Le montant doit être supérieur à 0")
        @Digits(integer = 13, fraction = 2, message = "Le montant accepte 13 chiffres et 2 décimales au maximum")
        BigDecimal amount,

        @NotNull(message = "La caisse est obligatoire") UUID stockLocationId,

        @NotBlank(message = "Dites à qui l'argent est remis")
        @Size(max = 100, message = "Le nom ne doit pas dépasser {max} caractères")
        String beneficiary,

        @Size(max = 200, message = "Le motif ne doit pas dépasser {max} caractères") @Nullable
        String reason) {}
