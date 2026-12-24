package org.vvs.valimbavaka.feature.stock.service.impl;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.vvs.valimbavaka.feature.stock.repository.StockBalance;
import org.vvs.valimbavaka.feature.stock.repository.StockMovementRepository;

@ExtendWith(MockitoExtension.class)
class ArticleStockCheckImplTest {

    private static final UUID ARTICLE_ID = UUID.randomUUID();

    @Mock
    private StockMovementRepository stockMovementRepository;

    @InjectMocks
    private ArticleStockCheckImpl sut;

    /** Two locations holding 2.5 and 0.5 have a whole total, but neither can be counted by the piece. */
    @ParameterizedTest
    @CsvSource({"3.000, 10.000, false", "2.500, 0.500, true", "0.000, 4.000, false"})
    void hasFractionalStock_twoLocations_looksAtEachLocation(BigDecimal first, BigDecimal second, boolean expected) {
        // Arrange
        when(stockMovementRepository.balances(List.of(ARTICLE_ID)))
                .thenReturn(List.of(
                        new StockBalance(ARTICLE_ID, UUID.randomUUID(), first),
                        new StockBalance(ARTICLE_ID, UUID.randomUUID(), second)));

        // Act + Assert
        assertThat(sut.hasFractionalStock(ARTICLE_ID)).isEqualTo(expected);
    }

    @Test
    void hasFractionalStock_articleNeverMoved_returnsFalse() {
        // Arrange
        when(stockMovementRepository.balances(List.of(ARTICLE_ID))).thenReturn(List.of());

        // Act + Assert
        assertThat(sut.hasFractionalStock(ARTICLE_ID)).isFalse();
    }
}
