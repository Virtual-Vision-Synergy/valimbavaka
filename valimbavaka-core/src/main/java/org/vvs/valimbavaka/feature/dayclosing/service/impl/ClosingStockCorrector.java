package org.vvs.valimbavaka.feature.dayclosing.service.impl;

import java.time.Clock;
import java.time.LocalDate;
import java.util.List;

import org.springframework.stereotype.Component;

import org.vvs.valimbavaka.feature.stock.domain.StockMovementCommand;
import org.vvs.valimbavaka.feature.stock.service.StockMovementService;

/**
 * Stock side of the lock (JR-08), in its transaction: the counted quantity becomes the stock. Only the closing of
 * today corrects it: since a forgotten day, the stock may have been sold, received or counted again.
 */
@Component
class ClosingStockCorrector {

    private final StockMovementService stockMovementService;
    private final Clock clock;

    ClosingStockCorrector(StockMovementService stockMovementService, Clock clock) {
        this.stockMovementService = stockMovementService;
        this.clock = clock;
    }

    /** Records the corrections that change something and returns how many there are; none for a past day. */
    int correct(LocalDate businessDate, List<StockMovementCommand> corrections) {
        if (!businessDate.equals(LocalDate.now(clock.withZone(DayClosingServiceImpl.BUSINESS_ZONE)))) {
            return 0;
        }
        var movements = corrections.stream()
                .filter(correction -> correction.quantity().signum() != 0)
                .toList();
        stockMovementService.recordAll(movements);
        return movements.size();
    }
}
