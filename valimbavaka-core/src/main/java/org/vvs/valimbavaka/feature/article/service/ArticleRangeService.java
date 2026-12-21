package org.vvs.valimbavaka.feature.article.service;

import org.vvs.valimbavaka.feature.article.dto.ArticleRangeChangeRDto;
import org.vvs.valimbavaka.feature.article.dto.ArticleRangeChangeWDto;
import org.vvs.valimbavaka.feature.article.dto.SellableArticleCountRDto;

/** Articles seen by range: move of a selection (ART-05) and number of products per range (PRO-01). */
public interface ArticleRangeService {

    /**
     * Moves the given articles to an active range in one transaction, with one journal line per article really
     * modified. 404 if an article is unknown, 422 if the range is unknown or inactive or if an article is not a
     * finished product: nothing is modified then.
     */
    ArticleRangeChangeRDto changeRange(ArticleRangeChangeWDto request);

    SellableArticleCountRDto getSellableCounts();
}
