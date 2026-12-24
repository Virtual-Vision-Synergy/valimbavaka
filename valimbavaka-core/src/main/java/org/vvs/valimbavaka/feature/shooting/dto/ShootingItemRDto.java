package org.vvs.valimbavaka.feature.shooting.dto;

import java.math.BigDecimal;
import java.util.UUID;

/**
 * Article taken out, as it was named when the exit was recorded, and what became of it so far (SRV-05): what is
 * neither returned, broken nor lost is still out.
 */
public record ShootingItemRDto(
        UUID articleId,
        String articleCode,
        String articleName,
        BigDecimal quantity,
        BigDecimal returnedQuantity,
        BigDecimal brokenQuantity,
        BigDecimal lostQuantity) {}
