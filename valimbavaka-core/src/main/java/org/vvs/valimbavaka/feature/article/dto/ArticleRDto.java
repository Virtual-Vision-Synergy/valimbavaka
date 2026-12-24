package org.vvs.valimbavaka.feature.article.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

import org.jspecify.annotations.Nullable;

import org.vvs.valimbavaka.feature.article.domain.ArticleType;
import org.vvs.valimbavaka.feature.article.domain.ArticleUnit;
import org.vvs.valimbavaka.security.json.PurchaseCost;

/** Read DTO for the article sheet. */
public record ArticleRDto(
        UUID id,
        String code,
        String name,
        @Nullable String barcode,
        ArticleType type,
        @Nullable UUID rangeId,
        ArticleUnit unit,
        @PurchaseCost @Nullable BigDecimal cost,
        @Nullable BigDecimal price,
        BigDecimal threshold,
        @Nullable UUID supplierId,
        boolean active,
        Instant createdAt,
        Instant updatedAt,
        long version) {

    /** 422 for a fraction of an article counted by the piece. */
    public void requireValidQuantity(BigDecimal quantity) {
        unit.requireValid(quantity, code + " · " + name);
    }
}
