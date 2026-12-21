package org.vvs.valimbavaka.feature.article.dto;

import java.util.List;

/** How many articles a promotion can reach (PRO-01): active finished products, in total and per range. */
public record SellableArticleCountRDto(long total, List<ArticleRangeCountRDto> ranges) {}
