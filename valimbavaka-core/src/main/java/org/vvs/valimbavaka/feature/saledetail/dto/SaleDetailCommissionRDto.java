package org.vvs.valimbavaka.feature.saledetail.dto;

import java.math.BigDecimal;
import java.util.UUID;

import org.jspecify.annotations.Nullable;

import org.vvs.valimbavaka.feature.commission.domain.CommissionBase;
import org.vvs.valimbavaka.feature.commission.domain.CommissionRateSource;
import org.vvs.valimbavaka.feature.commission.domain.CommissionStatus;

/**
 * Commission computed on a sale (COM-02) and the rule applied: {@code rateSource} is the level the rate comes from
 * (channel rule, seller's own rate, none), {@code ruleId} and {@code ruleName} identify the channel rule when it is the
 * source, {@code base} says whether the rate applied to the revenue or to the margin,
 * {@code costMissing} that an article sold has no known purchase cost and brings no margin.
 * A seller does not receive the base, the rate nor the rule of a commission on the margin (COM-09).
 */
public record SaleDetailCommissionRDto(
        UUID id,
        BigDecimal revenue,
        @Nullable BigDecimal baseAmount,
        CommissionBase base,
        @Nullable BigDecimal rate,
        CommissionRateSource rateSource,
        @Nullable UUID ruleId,
        @Nullable String ruleName,
        BigDecimal amount,
        CommissionStatus status,
        boolean costMissing) {}
