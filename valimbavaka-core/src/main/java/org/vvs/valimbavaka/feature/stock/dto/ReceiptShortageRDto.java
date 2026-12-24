package org.vvs.valimbavaka.feature.stock.dto;

import java.math.BigDecimal;
import java.util.UUID;

/** Article of a restock order delivered short (STK-07); {@code receivedQuantity} is zero when nothing came. */
public record ReceiptShortageRDto(
        UUID articleId,
        String articleCode,
        String articleName,
        BigDecimal orderedQuantity,
        BigDecimal receivedQuantity) {}
