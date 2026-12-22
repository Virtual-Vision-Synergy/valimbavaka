package org.vvs.valimbavaka.feature.sale.dto;

import java.math.BigDecimal;
import java.util.UUID;

import org.jspecify.annotations.Nullable;

/** Article sold on a day (VTE-07): quantity and amount after discount; no name when the article is unknown. */
public record SoldArticleRDto(
        UUID articleId,
        @Nullable String articleCode,
        @Nullable String articleName,
        BigDecimal quantity,
        BigDecimal amount) {}
