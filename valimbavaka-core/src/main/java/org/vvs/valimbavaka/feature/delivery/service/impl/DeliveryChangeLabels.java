package org.vvs.valimbavaka.feature.delivery.service.impl;

import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

import org.springframework.stereotype.Component;

import org.vvs.valimbavaka.feature.delivery.domain.DeliveryOrder;
import org.vvs.valimbavaka.feature.delivery.domain.DeliveryOrderChange;
import org.vvs.valimbavaka.feature.user.service.UserService;

/**
 * What a change of an order (LIV-09) says in the journal. The address and the phone belong to the customer: the journal
 * says that they changed, never their value.
 */
@Component
class DeliveryChangeLabels {

    private static final DateTimeFormatter DATE_FORMAT = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private final UserService userService;

    DeliveryChangeLabels(UserService userService) {
        this.userService = userService;
    }

    /** One label per change, read before it is applied; empty if nothing changes. */
    List<String> of(DeliveryOrder order, DeliveryOrderChange change) {
        var labels = new ArrayList<String>();
        if (!order.getDriverId().equals(change.driverId())) {
            labels.add("livreur %s → %s".formatted(name(order.getDriverId()), name(change.driverId())));
        }
        if (!order.getScheduledDate().equals(change.scheduledDate())) {
            labels.add("date %s → %s"
                    .formatted(
                            DATE_FORMAT.format(order.getScheduledDate()), DATE_FORMAT.format(change.scheduledDate())));
        }
        if (!order.getAddress().equals(change.address()) || !Objects.equals(order.getDistrict(), change.district())) {
            labels.add("adresse");
        }
        if (!order.getCustomerPhone().equals(change.customerPhone())) {
            labels.add("téléphone");
        }
        return labels;
    }

    private String name(UUID driverId) {
        var driver = userService.getUserById(driverId);
        return driver.firstName() + " " + driver.lastName();
    }
}
