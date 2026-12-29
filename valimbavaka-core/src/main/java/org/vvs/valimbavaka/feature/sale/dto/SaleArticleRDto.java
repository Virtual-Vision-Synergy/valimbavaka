package org.vvs.valimbavaka.feature.sale.dto;

import java.math.BigDecimal;
import java.util.Map;
import java.util.UUID;

import org.jspecify.annotations.Nullable;

import org.vvs.valimbavaka.feature.article.domain.ArticleUnit;

/**
 * Article that can be sold (active finished product with a price).
 *
 * @param unit a piece is sold whole; the till accepts decimals for the kilogram and the liter (VTE-19)
 * @param stock quantity per stock location of the channels (location id → quantity); a location where the article
 *     never moved is absent (zero)
 */
public record SaleArticleRDto(
        UUID id,
        String code,
        @Nullable String barcode,
        String name,
        @Nullable UUID rangeId,
        BigDecimal price,
        ArticleUnit unit,
        Map<UUID, BigDecimal> stock) {}
