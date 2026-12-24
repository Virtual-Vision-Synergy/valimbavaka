package org.vvs.valimbavaka.feature.dayclosing.service.impl;

import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

import org.springframework.stereotype.Component;

import org.vvs.valimbavaka.feature.stock.domain.StockMovementCommand;
import org.vvs.valimbavaka.feature.stock.service.StockDayLedgerService;
import org.vvs.valimbavaka.feature.stock.service.StockMovementService;

/**
 * Stock side of the lock (JR-08), in its transaction: the counted quantity becomes the stock. For a forgotten day,
 * only the articles that did not move since are corrected (JR-09): what was sold, received or counted after that day
 * already starts from another quantity.
 */
@Component
class ClosingStockCorrector {

    private final StockMovementService stockMovementService;
    private final StockDayLedgerService stockDayLedgerService;
    private final Clock clock;

    ClosingStockCorrector(
            StockMovementService stockMovementService, StockDayLedgerService stockDayLedgerService, Clock clock) {
        this.stockMovementService = stockMovementService;
        this.stockDayLedgerService = stockDayLedgerService;
        this.clock = clock;
    }

    /** Records the corrections that change something and returns how many there are. */
    int correct(LocalDate businessDate, List<StockMovementCommand> corrections) {
        var changes = corrections.stream()
                .filter(correction -> correction.quantity().signum() != 0)
                .toList();
        var today = LocalDate.now(clock.withZone(DayClosingServiceImpl.BUSINESS_ZONE));
        var movements = businessDate.isBefore(today) ? stillAsCounted(businessDate, changes) : changes;
        stockMovementService.recordAll(movements);
        return movements.size();
    }

    private List<StockMovementCommand> stillAsCounted(LocalDate businessDate, List<StockMovementCommand> changes) {
        var locationIds = changes.stream().map(StockMovementCommand::locationId).collect(Collectors.toSet());
        var nextDay = businessDate
                .plusDays(1)
                .atStartOfDay(DayClosingServiceImpl.BUSINESS_ZONE)
                .toInstant();
        var moved = stockDayLedgerService.getMovementTotals(nextDay, clock.instant(), locationIds).stream()
                .map(total -> new LineKey(total.locationId(), total.articleId()))
                .collect(Collectors.toSet());
        return changes.stream()
                .filter(change -> !moved.contains(new LineKey(change.locationId(), change.articleId())))
                .toList();
    }

    private record LineKey(UUID locationId, UUID articleId) {}
}
