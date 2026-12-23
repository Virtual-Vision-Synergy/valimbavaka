package org.vvs.valimbavaka.feature.stock.dto;

import java.math.BigDecimal;
import java.util.UUID;

import org.vvs.valimbavaka.security.json.PurchaseCost;

/** Received line (STK-06): code and name as they were at reception time, {@code lineCost} = quantity x unit cost. */
public record SupplierReceiptLineRDto(
        UUID articleId,
        String articleCode,
        String articleName,
        BigDecimal quantity,
        @PurchaseCost BigDecimal unitCost,
        @PurchaseCost BigDecimal lineCost) {}
