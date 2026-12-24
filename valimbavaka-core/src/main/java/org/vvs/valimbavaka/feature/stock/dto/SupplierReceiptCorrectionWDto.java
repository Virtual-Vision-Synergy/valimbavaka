package org.vvs.valimbavaka.feature.stock.dto;

import java.math.BigDecimal;
import java.util.UUID;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

import org.jspecify.annotations.Nullable;

/**
 * Correction of one line of a supplier receipt (STK-07).
 *
 * @param quantity quantity really received, zero when the article never came
 * @param unitCost unit purchase cost really paid, in ariary
 * @param locationId where the difference of quantity enters or leaves; absent = the location of the receipt
 */
public record SupplierReceiptCorrectionWDto(
        @NotNull(message = "L'article est obligatoire") UUID articleId,

        @NotNull(message = "La quantité est obligatoire")
        @PositiveOrZero(message = "La quantité ne peut pas être négative")
        @Digits(integer = 9, fraction = 3, message = "La quantité accepte 9 chiffres et 3 décimales au maximum")
        BigDecimal quantity,

        @NotNull(message = "Le coût unitaire est obligatoire")
        @DecimalMin(value = "0", message = "Le coût unitaire ne peut pas être négatif")
        @Digits(integer = 12, fraction = 2, message = "Le coût unitaire a trop de chiffres")
        BigDecimal unitCost,

        @Nullable UUID locationId,

        @NotBlank(message = "Le motif est obligatoire")
        @Size(max = 500, message = "Le motif ne doit pas dépasser {max} caractères")
        String reason) {}
