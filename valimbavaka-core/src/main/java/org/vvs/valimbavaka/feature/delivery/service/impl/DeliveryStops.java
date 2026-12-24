package org.vvs.valimbavaka.feature.delivery.service.impl;

import java.time.LocalDate;
import java.util.UUID;

import org.springframework.stereotype.Component;

import org.vvs.valimbavaka.feature.delivery.repository.DeliveryOrderRepository;

/** Position given to an order that joins a round, at its creation (LIV-01) or when it is moved (LIV-09). */
@Component
class DeliveryStops {

    private final DeliveryOrderRepository orderRepository;

    DeliveryStops(DeliveryOrderRepository orderRepository) {
        this.orderRepository = orderRepository;
    }

    /** Last position of the round; the round stays locked until the end of the transaction. */
    int next(UUID driverId, LocalDate day) {
        orderRepository.lockRound("delivery-round:" + driverId + ":" + day);
        return orderRepository.nextStopNumber(driverId, day);
    }
}
