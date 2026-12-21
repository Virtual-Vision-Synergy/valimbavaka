package org.vvs.valimbavaka.feature.article.dto;

import java.util.UUID;

/** Active finished products of one range; a range without any product is absent (zero). */
public record ArticleRangeCountRDto(UUID rangeId, long count) {}
