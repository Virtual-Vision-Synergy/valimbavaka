package org.vvs.valimbavaka.feature.user.dto;

import java.math.BigDecimal;
import java.util.UUID;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import org.jspecify.annotations.Nullable;

/**
 * DTO d'écriture (modification) d'un utilisateur. Le mot de passe ne se modifie pas ici ; canal, commission et objectif
 * mensuel (COM-04) sont réservés au rôle vendeuse.
 */
public record UpdateUserWDto(
        @NotBlank(message = "L'email est obligatoire")
        @Email(message = "L'email doit être une adresse email valide")
        @Size(max = 255, message = "L'email ne doit pas dépasser {max} caractères")
        String email,

        @NotBlank(message = "Le prénom est obligatoire")
        @Size(max = 100, message = "Le prénom ne doit pas dépasser {max} caractères")
        String firstName,

        @NotBlank(message = "Le nom est obligatoire")
        @Size(max = 100, message = "Le nom ne doit pas dépasser {max} caractères")
        String lastName,

        @NotNull(message = "Le rôle est obligatoire") UUID roleId,

        @Nullable UUID salesChannelId,

        @DecimalMin(value = "0.00", message = "Le taux de commission ne peut pas être négatif")
        @DecimalMax(value = "100.00", message = "Le taux de commission ne peut pas dépasser {value} %")
        @Digits(integer = 3, fraction = 2, message = "Le taux de commission accepte 2 décimales au maximum")
        @Nullable
        BigDecimal commissionRate,

        @DecimalMin(value = "0.00", inclusive = false, message = "L'objectif mensuel doit être supérieur à 0")
        @Digits(integer = 17, fraction = 2, message = "L'objectif mensuel accepte 2 décimales au maximum")
        @Nullable
        BigDecimal monthlyTarget,

        @NotNull(message = "Le statut actif est obligatoire")
        Boolean active) {

    /**
     * An address pasted with spaces around it is the same address. The request may omit it: {@code null} reaches this
     * constructor before the validation refuses it.
     */
    @SuppressWarnings("ConstantValue")
    public UpdateUserWDto {
        email = email == null ? email : email.strip();
    }
}
