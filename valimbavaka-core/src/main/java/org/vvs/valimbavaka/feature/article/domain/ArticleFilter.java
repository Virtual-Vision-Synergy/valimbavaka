package org.vvs.valimbavaka.feature.article.domain;

import java.util.List;
import java.util.UUID;

import org.jspecify.annotations.Nullable;

/**
 * Optional filters of the article list; a null criterion means "all".
 *
 * @param ids articles picked one by one on the screen; when given, it replaces every other criterion and the search
 */
public record ArticleFilter(
        @Nullable ArticleType type,
        @Nullable UUID rangeId,
        @Nullable UUID supplierId,
        @Nullable Boolean active,
        @Nullable List<UUID> ids) {

    public ArticleFilter(
            @Nullable ArticleType type, @Nullable UUID rangeId, @Nullable UUID supplierId, @Nullable Boolean active) {
        this(type, rangeId, supplierId, active, null);
    }
}
