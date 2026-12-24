package org.vvs.valimbavaka.feature.article.service;

import java.util.UUID;

/** What the article sheet needs to know of the stock; implemented by the stock feature, which depends on this one. */
public interface ArticleStockCheck {

    /** True if a location holds a fraction of the article (2.5 kg): it cannot be counted by the piece (STK-07). */
    boolean hasFractionalStock(UUID articleId);
}
