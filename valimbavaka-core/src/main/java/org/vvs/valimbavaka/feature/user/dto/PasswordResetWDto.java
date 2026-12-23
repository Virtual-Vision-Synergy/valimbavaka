package org.vvs.valimbavaka.feature.user.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Mot de passe provisoire donné par un administrateur ; son titulaire le change à la connexion. */
public record PasswordResetWDto(
        @NotBlank(message = "Le mot de passe est obligatoire")
        @Size(min = 15, max = 128, message = "Le mot de passe doit contenir entre {min} et {max} caractères")
        String password) {

    /** Le mot de passe n'apparaît jamais dans un journal applicatif. */
    @Override
    public String toString() {
        return "PasswordResetWDto[password=***]";
    }
}
