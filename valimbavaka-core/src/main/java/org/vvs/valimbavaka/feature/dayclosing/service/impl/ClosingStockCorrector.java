package org.vvs.valimbavaka.feature.dayclosing.service.impl;

import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

import org.springframework.stereotype.Component;

import org.vvs.valimbavaka.feature.stock.domain.StockMovementCommand;
import org.vvs.valimbavaka.feature.stock.domain.StockMovementType;
import org.vvs.valimbavaka.feature.stock.dto.StockMovementTotalRDto;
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
    int correct(LocalDate businessDate, List<ClosingCorrection> corrections) {
        var changes = corrections.stream()
                .filter(correction -> correction.movement().quantity().signum() != 0)
                .toList();
        var today = LocalDate.now(clock.withZone(DayClosingServiceImpl.BUSINESS_ZONE));
        var kept = businessDate.isBefore(today) ? stillTrue(businessDate, changes) : changes;
        var movements = kept.stream().map(ClosingCorrection::movement).toList();
        stockMovementService.recordAll(movements);
        return movements.size();
    }

    /**
     * A line counted that evening keeps its gap whatever was sold since, unless an inventory or another closing has
     * set the stock right in the meantime. A line counted the next day is only corrected if the article did not move:
     * nobody can say whether the count includes this morning's sales.
     */
    private List<ClosingCorrection> stillTrue(LocalDate businessDate, List<ClosingCorrection> changes) {
        var nextDay = businessDate
                .plusDays(1)
                .atStartOfDay(DayClosingServiceImpl.BUSINESS_ZONE)
                .toInstant();
        var locationIds =
                changes.stream().map(change -> change.movement().locationId()).collect(Collectors.toSet());
        var since = stockDayLedgerService.getMovementTotals(nextDay, clock.instant(), locationIds);
        var moved = since.stream().map(LineKey::of).collect(Collectors.toSet());
        var setRight = since.stream()
                .filter(total -> total.type() == StockMovementType.INVENTORY)
                .map(LineKey::of)
                .collect(Collectors.toSet());
        return changes.stream()
                .filter(change -> {
                    var key = LineKey.of(change.movement());
                    return change.countedAt().isBefore(nextDay) ? !setRight.contains(key) : !moved.contains(key);
                })
                .toList();
    }

    private record LineKey(UUID locationId, UUID articleId) {

        static LineKey of(StockMovementTotalRDto total) {
            return new LineKey(total.locationId(), total.articleId());
        }

        static LineKey of(StockMovementCommand movement) {
            return new LineKey(movement.locationId(), movement.articleId());
        }
    }
}
