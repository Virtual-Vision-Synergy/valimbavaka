package org.vvs.valimbavaka.feature.dashboard.dto;

import java.math.BigDecimal;
import java.util.UUID;

import org.jspecify.annotations.Nullable;

/** Net turnover and number of sales of one seller over the month or period; {@code target} may be {@code null}. */
public record SellerPerformanceRDto(
        UUID sellerId,
        String name,
        BigDecimal revenue,
        long salesCount,
        @Nullable BigDecimal target) {}
