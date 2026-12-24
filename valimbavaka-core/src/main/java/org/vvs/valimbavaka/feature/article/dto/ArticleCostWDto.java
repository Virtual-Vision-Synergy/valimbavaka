package org.vvs.valimbavaka.feature.article.dto;

import java.math.BigDecimal;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;

/** Purchase cost of an article, alone (STK-07): taken from a supplier receipt when the administrator accepts it. */
public record ArticleCostWDto(
        @NotNull(message = "Le coût d'achat est obligatoire")
        @DecimalMin(value = "0", message = "Le coût d'achat ne peut pas être négatif")
        @Digits(integer = 12, fraction = 2, message = "Le coût d'achat a trop de chiffres")
        BigDecimal cost) {}
