package org.vvs.valimbavaka.feature.shooting.dto;

import java.math.BigDecimal;
import java.util.UUID;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;

/**
 * What became of one article taken out (SRV-05), in this return only: {@code returned} goes back to the stock, {@code
 * broken} and {@code lost} never do.
 */
public record ShootingReturnItemWDto(
        @NotNull(message = "L'article est obligatoire") UUID articleId,

        @NotNull(message = "La quantité rendue est obligatoire")
        @DecimalMin(value = "0", message = "La quantité rendue ne peut pas être négative")
        @Digits(integer = 9, fraction = 3, message = "La quantité accepte 3 décimales au maximum")
        BigDecimal returned,

        @NotNull(message = "La quantité cassée est obligatoire")
        @DecimalMin(value = "0", message = "La quantité cassée ne peut pas être négative")
        @Digits(integer = 9, fraction = 3, message = "La quantité accepte 3 décimales au maximum")
        BigDecimal broken,

        @NotNull(message = "La quantité perdue est obligatoire")
        @DecimalMin(value = "0", message = "La quantité perdue ne peut pas être négative")
        @Digits(integer = 9, fraction = 3, message = "La quantité accepte 3 décimales au maximum")
        BigDecimal lost) {}
