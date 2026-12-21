package org.vvs.valimbavaka.feature.article.domain;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import org.vvs.valimbavaka.core.exception.BusinessException;

/** Whole quantities for an article counted by the piece, decimals kept for the kilogram and the liter. */
class ArticleUnitTest {

    private static final String LABEL = "ART-0031 · Savon noir 100 g";

    @Test
    void requireValid_halfAPiece_throwsBusinessExceptionNamingTheArticle() {
        assertThatThrownBy(() -> ArticleUnit.PIECE.requireValid(new BigDecimal("0.500"), LABEL))
                .isInstanceOf(BusinessException.class)
                .hasMessage("L'article ART-0031 · Savon noir 100 g se compte à la pièce : la quantité 0,5 doit être un"
                        + " nombre entier.");
    }

    @ParameterizedTest
    @CsvSource({"PIECE,1", "PIECE,2.000", "PIECE,100", "KILOGRAM,0.5", "LITER,1.125"})
    void requireValid_quantityAllowedByTheUnit_isAccepted(ArticleUnit unit, BigDecimal quantity) {
        assertThatCode(() -> unit.requireValid(quantity, LABEL)).doesNotThrowAnyException();
    }
}
