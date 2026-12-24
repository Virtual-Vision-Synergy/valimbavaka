package org.vvs.valimbavaka.feature.salonservice.service.impl;

import java.math.BigDecimal;
import java.util.List;
import java.util.function.UnaryOperator;

import org.vvs.valimbavaka.feature.salonservice.domain.ServiceRecord;
import org.vvs.valimbavaka.feature.stock.domain.StockMovementCommand;
import org.vvs.valimbavaka.feature.stock.domain.StockMovementType;

/** Stock movements of a performed service, one per consumed product: the « salon » type of STK-01. */
final class SalonMovements {

    static final StockMovementType TYPE = StockMovementType.TRADE_SHOW;

    private SalonMovements() {}

    /** Products taken out of the salon when the service is recorded. */
    static List<StockMovementCommand> consumed(ServiceRecord serviceRecord) {
        return movements(serviceRecord, BigDecimal::negate);
    }

    /** The same products put back when the service is cancelled (SRV-05). */
    static List<StockMovementCommand> restored(ServiceRecord serviceRecord) {
        return movements(serviceRecord, UnaryOperator.identity());
    }

    private static List<StockMovementCommand> movements(ServiceRecord serviceRecord, UnaryOperator<BigDecimal> sign) {
        return serviceRecord.getProducts().stream()
                .map(product -> new StockMovementCommand(
                        product.getArticleId(),
                        serviceRecord.getLocationId(),
                        TYPE,
                        sign.apply(product.getQuantity()),
                        serviceRecord.getId()))
                .toList();
    }
}
