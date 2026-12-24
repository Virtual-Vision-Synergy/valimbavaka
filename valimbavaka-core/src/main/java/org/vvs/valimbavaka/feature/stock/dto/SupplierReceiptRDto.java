package org.vvs.valimbavaka.feature.stock.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import org.jspecify.annotations.Nullable;

import org.vvs.valimbavaka.security.json.PurchaseCost;
import org.vvs.valimbavaka.shared.operation.OperationStatus;

/**
 * Supplier receipt (STK-06): {@code VALIDATED}, or {@code REVERSED} once corrected by inverse movements. Lines in
 * the order they were entered; {@code totalCost} is the sum of the line costs. {@code shortages}: articles of
 * the restock order received in a smaller quantity than ordered, or not at all; empty when the receipt is reversed
 * (STK-07).
 */
public record SupplierReceiptRDto(
        UUID id,
        String number,
        OperationStatus status,
        UUID supplierId,
        String supplierName,
        UUID locationId,
        @Nullable UUID restockOrderId,
        @Nullable String note,
        Instant createdAt,
        @PurchaseCost BigDecimal totalCost,
        List<SupplierReceiptLineRDto> lines,
        List<ReceiptShortageRDto> shortages) {}
