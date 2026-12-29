package org.vvs.valimbavaka.feature.stock.dto;

import java.math.BigDecimal;
import java.util.UUID;

/**
 * Quantity of an article in one location; {@code code} is the stable referential code (e.g. WAREHOUSE).
 *
 * @param moved false when the article never moved there: its zero quantity is not an out of stock
 */
public record StockLocationQuantityRDto(
        UUID locationId, String code, String label, BigDecimal quantity, boolean moved) {}
