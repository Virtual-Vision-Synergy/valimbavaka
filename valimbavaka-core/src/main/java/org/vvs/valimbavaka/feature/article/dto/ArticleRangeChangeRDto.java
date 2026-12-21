package org.vvs.valimbavaka.feature.article.dto;

/** Outcome of a range change (ART-05): {@code unchanged} articles were already in the range. */
public record ArticleRangeChangeRDto(int updated, int unchanged) {}
