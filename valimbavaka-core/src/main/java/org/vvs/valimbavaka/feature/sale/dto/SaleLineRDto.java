package org.vvs.valimbavaka.feature.sale.dto;

import java.math.BigDecimal;
import java.util.UUID;

/**
 * Sale line with its frozen unit price; the purchase cost is not exposed. {@code offeredQuantity} is the part of the
 * quantity given away (VTE-10): its value is in the discount of the sale.
 */
public record SaleLineRDto(
        UUID articleId, BigDecimal quantity, BigDecimal offeredQuantity, BigDecimal unitPrice, BigDecimal lineTotal) {}
