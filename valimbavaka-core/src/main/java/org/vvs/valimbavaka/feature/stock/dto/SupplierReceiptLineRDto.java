package org.vvs.valimbavaka.feature.stock.dto;

import java.math.BigDecimal;
import java.util.UUID;

import org.jspecify.annotations.Nullable;

import org.vvs.valimbavaka.security.json.PurchaseCost;

/**
 * Received line (STK-06): code and name as they were at reception time, {@code lineCost} = quantity x unit cost.
 * {@code articleCost}: current purchase cost of the article sheet, null without cost (STK-07).
 */
public record SupplierReceiptLineRDto(
        UUID articleId,
        String articleCode,
        String articleName,
        BigDecimal quantity,
        @PurchaseCost BigDecimal unitCost,
        @PurchaseCost BigDecimal lineCost,
        @PurchaseCost @Nullable BigDecimal articleCost) {}
