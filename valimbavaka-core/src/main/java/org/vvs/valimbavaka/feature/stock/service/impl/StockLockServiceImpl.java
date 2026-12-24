package org.vvs.valimbavaka.feature.stock.service.impl;

import java.util.Collection;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import org.vvs.valimbavaka.feature.stock.domain.StockKey;
import org.vvs.valimbavaka.feature.stock.repository.StockMovementRepository;
import org.vvs.valimbavaka.feature.stock.service.StockLockService;

@Service
@Transactional(readOnly = true)
public class StockLockServiceImpl implements StockLockService {

    private final StockMovementRepository stockMovementRepository;

    StockLockServiceImpl(StockMovementRepository stockMovementRepository) {
        this.stockMovementRepository = stockMovementRepository;
    }

    @Override
    @Transactional
    public void lockAll(Collection<StockKey> keys) {
        keys.stream()
                .map(key -> StockMovementPolicy.lockKey(key.articleId(), key.locationId()))
                .distinct()
                .sorted()
                .forEach(stockMovementRepository::lock);
    }
}
