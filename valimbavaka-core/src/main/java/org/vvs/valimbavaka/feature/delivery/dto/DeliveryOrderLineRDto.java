package org.vvs.valimbavaka.feature.delivery.dto;

import java.math.BigDecimal;
import java.util.UUID;

/**
 * Line of an order, {@code articleName} as on the article sheet today:
 * unit price copied at creation, {@code amount} = quantity × unit price (2 decimals).
 */
public record DeliveryOrderLineRDto(
        UUID articleId, String articleName, BigDecimal quantity, BigDecimal unitPrice, BigDecimal amount) {}
