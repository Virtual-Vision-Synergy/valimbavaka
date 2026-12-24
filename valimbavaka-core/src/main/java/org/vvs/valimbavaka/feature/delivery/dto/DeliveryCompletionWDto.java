package org.vvs.valimbavaka.feature.delivery.dto;

import org.jspecify.annotations.Nullable;

import org.vvs.valimbavaka.feature.delivery.domain.DeliveryPayment;

/**
 * How the customer paid at the door (LIV-09). Without it (older client, entry already waiting offline) the sale is
 * paid on delivery, counted as cash.
 */
public record DeliveryCompletionWDto(@Nullable DeliveryPayment paymentMethod) {}
