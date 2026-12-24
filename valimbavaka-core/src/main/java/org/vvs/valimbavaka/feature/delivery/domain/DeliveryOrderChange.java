package org.vvs.valimbavaka.feature.delivery.domain;

import java.time.LocalDate;
import java.util.UUID;

import org.jspecify.annotations.Nullable;

/** Checked change of an order that has not left yet (LIV-09): its round, and where and how to reach the customer. */
public record DeliveryOrderChange(
        UUID driverId,
        LocalDate scheduledDate,
        String customerPhone,
        String address,
        @Nullable String district) {}
