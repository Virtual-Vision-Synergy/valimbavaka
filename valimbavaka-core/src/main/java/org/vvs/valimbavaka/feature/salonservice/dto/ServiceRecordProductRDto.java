package org.vvs.valimbavaka.feature.salonservice.dto;

import java.math.BigDecimal;
import java.util.UUID;

import org.jspecify.annotations.Nullable;

/**
 * Product consumed by a performed service: code and name copied when recorded, quantity in the article's unit.
 *
 * @param recipeQuantity quantity of the recipe when recorded: 0 = not in the recipe, {@code null} = unknown (SRV-05)
 * @param aboveRecipe more was consumed than the recipe says
 */
public record ServiceRecordProductRDto(
        UUID articleId,
        String articleCode,
        String articleName,
        BigDecimal quantity,
        @Nullable BigDecimal recipeQuantity,
        boolean aboveRecipe) {}
