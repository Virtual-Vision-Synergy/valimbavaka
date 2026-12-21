package org.vvs.valimbavaka.feature.article.repository;

import java.util.UUID;

import org.jspecify.annotations.Nullable;

/** Number of active finished products of a range (PRO-01); {@code null} = products left without range. */
public record ArticleRangeCount(@Nullable UUID rangeId, long count) {}
