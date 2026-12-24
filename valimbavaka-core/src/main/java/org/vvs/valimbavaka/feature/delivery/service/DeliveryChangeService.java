package org.vvs.valimbavaka.feature.delivery.service;

import java.util.UUID;

import org.vvs.valimbavaka.feature.delivery.dto.DeliveryCancellationWDto;
import org.vvs.valimbavaka.feature.delivery.dto.DeliveryOrderRDto;
import org.vvs.valimbavaka.feature.delivery.dto.DeliveryOrderUpdateWDto;

/** What the administrator can still do on an order that has not left (LIV-09): change it or cancel it. */
public interface DeliveryChangeService {

    /**
     * Changes the driver, the day, the address and the phone; an order that joins another round goes to its end. The
     * stock does not move: every driver takes the articles from the same delivery location. Traced in the journal,
     * nothing is written if nothing changes. 404 if the order is unknown; 409 if it is no longer {@code TO_PREPARE} or
     * changed since it was read; 422 if the new driver is unknown, inactive or not a driver, or the new day is past.
     */
    DeliveryOrderRDto updateOrder(UUID orderId, DeliveryOrderUpdateWDto request);

    /**
     * Cancels the order with its reason; the articles already moved to the delivery location go back to the warehouse.
     * Traced in the journal, all or nothing. 404 if the order is unknown; 409 if it is no longer {@code TO_PREPARE}.
     */
    DeliveryOrderRDto cancelOrder(UUID orderId, DeliveryCancellationWDto request);
}
