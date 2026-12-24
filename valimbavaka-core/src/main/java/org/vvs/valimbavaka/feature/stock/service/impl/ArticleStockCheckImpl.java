package org.vvs.valimbavaka.feature.stock.service.impl;

import java.util.List;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import org.vvs.valimbavaka.feature.article.service.ArticleStockCheck;
import org.vvs.valimbavaka.feature.stock.repository.StockMovementRepository;

@Service
@Transactional(readOnly = true)
public class ArticleStockCheckImpl implements ArticleStockCheck {

    private final StockMovementRepository stockMovementRepository;

    ArticleStockCheckImpl(StockMovementRepository stockMovementRepository) {
        this.stockMovementRepository = stockMovementRepository;
    }

    @Override
    public boolean hasFractionalStock(UUID articleId) {
        return stockMovementRepository.balances(List.of(articleId)).stream()
                .anyMatch(balance -> balance.quantity().stripTrailingZeros().scale() > 0);
    }
}
