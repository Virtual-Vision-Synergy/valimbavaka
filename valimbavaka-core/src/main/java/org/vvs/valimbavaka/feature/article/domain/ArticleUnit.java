package org.vvs.valimbavaka.feature.article.domain;

import java.math.BigDecimal;

import org.vvs.valimbavaka.core.exception.BusinessException;
import org.vvs.valimbavaka.shared.text.FrenchNumbers;

/** Management unit of an article: a piece is indivisible, kilograms and liters accept decimals. */
public enum ArticleUnit {
    PIECE("pièce"),
    KILOGRAM("kg"),
    LITER("L");

    private final String label;

    ArticleUnit(String label) {
        this.label = label;
    }

    /** Short French label printed on the documents. */
    public String label() {
        return label;
    }

    /**
     * Single rule of the quantities sold, ordered for delivery or received: whole for {@link #PIECE}.
     *
     * @param articleLabel article named by the message (code and name)
     * @throws BusinessException (422) if the unit is indivisible and the quantity has decimals
     */
    public void requireValid(BigDecimal quantity, String articleLabel) {
        if (this == PIECE && quantity.stripTrailingZeros().scale() > 0) {
            var shown = FrenchNumbers.number(quantity);
            throw new BusinessException("L'article %s se compte à la pièce : la quantité %s doit être un nombre entier."
                    .formatted(articleLabel, shown));
        }
    }
}
