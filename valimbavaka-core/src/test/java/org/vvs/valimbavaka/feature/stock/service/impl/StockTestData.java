package org.vvs.valimbavaka.feature.stock.service.impl;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

import org.jspecify.annotations.Nullable;

import org.vvs.valimbavaka.feature.article.domain.ArticleType;
import org.vvs.valimbavaka.feature.article.domain.ArticleUnit;
import org.vvs.valimbavaka.feature.article.dto.ArticleRDto;

final class StockTestData {

    private StockTestData() {}

    static ArticleRDto article(UUID id, String code) {
        return article(id, code, "40");
    }

    static ArticleRDto article(UUID id, String code, String threshold) {
        return article(id, code, threshold, null);
    }

    static ArticleRDto article(UUID id, String code, String threshold, @Nullable UUID supplierId) {
        return article(id, code, threshold, supplierId, true);
    }

    static ArticleRDto deactivated(UUID id, String code) {
        return article(id, code, "40", null, false);
    }

    private static ArticleRDto article(
            UUID id, String code, String threshold, @Nullable UUID supplierId, boolean active) {
        return new ArticleRDto(
                id,
                code,
                "Savon noir 100 g",
                null,
                ArticleType.FINISHED,
                null,
                ArticleUnit.PIECE,
                null,
                null,
                new BigDecimal(threshold),
                supplierId,
                active,
                Instant.parse("2026-10-29T08:00:00Z"),
                Instant.parse("2026-10-29T08:00:00Z"),
                0);
    }
}
