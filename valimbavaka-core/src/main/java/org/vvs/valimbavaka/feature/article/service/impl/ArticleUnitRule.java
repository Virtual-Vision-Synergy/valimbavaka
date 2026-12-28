package org.vvs.valimbavaka.feature.article.service.impl;

import org.springframework.stereotype.Component;

import org.vvs.valimbavaka.core.exception.BusinessException;
import org.vvs.valimbavaka.feature.article.domain.Article;
import org.vvs.valimbavaka.feature.article.domain.ArticleUnit;
import org.vvs.valimbavaka.feature.article.service.ArticleStockCheck;

/** An article counted by the piece has no fraction in stock (STK-07); same rule for the sheet and the import. */
@Component
class ArticleUnitRule {

    private static final String FRACTIONAL_STOCK =
            "Le stock de cet article n'est pas entier : corrigez-le par un inventaire avant de le compter à la pièce.";

    private final ArticleStockCheck stockCheck;

    ArticleUnitRule(ArticleStockCheck stockCheck) {
        this.stockCheck = stockCheck;
    }

    /** 422 when the article would be counted by the piece while a location holds a fraction of it. */
    void check(Article article, ArticleUnit newUnit) {
        var switched = newUnit == ArticleUnit.PIECE && article.getUnit() != ArticleUnit.PIECE;
        if (switched && stockCheck.hasFractionalStock(article.getId())) {
            throw new BusinessException(FRACTIONAL_STOCK);
        }
    }
}
