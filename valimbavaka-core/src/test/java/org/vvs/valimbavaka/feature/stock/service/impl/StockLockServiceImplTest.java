package org.vvs.valimbavaka.feature.stock.service.impl;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.vvs.valimbavaka.feature.stock.domain.StockKey;
import org.vvs.valimbavaka.feature.stock.repository.StockMovementRepository;

@ExtendWith(MockitoExtension.class)
class StockLockServiceImplTest {

    @Mock
    private StockMovementRepository stockMovementRepository;

    @InjectMocks
    private StockLockServiceImpl sut;

    @Test
    void lockAll_unorderedKeysWithADuplicate_locksEachOnceInAStableOrder() {
        // Arrange
        var store = UUID.fromString("00000000-0000-0000-0000-000000000001");
        var warehouse = UUID.fromString("00000000-0000-0000-0000-000000000002");
        var article = UUID.fromString("10000000-0000-0000-0000-000000000000");

        // Act
        sut.lockAll(List.of(
                new StockKey(article, warehouse), new StockKey(article, store), new StockKey(article, warehouse)));

        // Assert
        var keys = ArgumentCaptor.forClass(String.class);
        verify(stockMovementRepository, times(2)).lock(keys.capture());
        assertThat(keys.getAllValues()).containsExactly(article + ":" + store, article + ":" + warehouse);
    }
}
