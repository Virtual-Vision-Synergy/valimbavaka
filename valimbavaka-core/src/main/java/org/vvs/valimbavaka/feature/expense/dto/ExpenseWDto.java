package org.vvs.valimbavaka.feature.expense.dto;

import java.math.BigDecimal;
import java.util.UUID;

import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import org.jspecify.annotations.Nullable;

import org.vvs.valimbavaka.feature.expense.domain.ExpenseCategory;
import org.vvs.valimbavaka.feature.expense.domain.ExpensePayment;

/** New expense (DEP-01); its number, day, author and status are set by the server. */
public record ExpenseWDto(
        @NotNull(message = "Le montant est obligatoire")
        @Positive(message = "Le montant doit être supérieur à 0")
        @Digits(integer = 13, fraction = 2, message = "Le montant accepte 13 chiffres et 2 décimales au maximum")
        BigDecimal amount,

        @NotNull(message = "La catégorie est obligatoire") ExpenseCategory category,

        @NotNull(message = "Le moyen de paiement est obligatoire")
        ExpensePayment paymentMethod,

        @NotNull(message = "La caisse est obligatoire") UUID stockLocationId,

        @NotBlank(message = "Le motif est obligatoire")
        @Size(max = 200, message = "Le motif ne doit pas dépasser {max} caractères")
        String reason,

        @Size(max = 100, message = "Le bénéficiaire ne doit pas dépasser {max} caractères") @Nullable
        String beneficiary) {}
