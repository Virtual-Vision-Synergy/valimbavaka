package org.vvs.valimbavaka.feature.dashboard.dto;

import java.math.BigDecimal;
import java.util.UUID;

import org.jspecify.annotations.Nullable;

/**
 * Net turnover and number of sales of one seller over the month or period; {@code target} may be {@code null}.
 * {@code achieved}: her sales and salon services of the month, compared with the target as in her own follow-up
 * (COM-09); {@code null} without a target.
 */
public record SellerPerformanceRDto(
        UUID sellerId,
        String name,
        BigDecimal revenue,
        long salesCount,
        @Nullable BigDecimal target,
        @Nullable BigDecimal achieved) {}
