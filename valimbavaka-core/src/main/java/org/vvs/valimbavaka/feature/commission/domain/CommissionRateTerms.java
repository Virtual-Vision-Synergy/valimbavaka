package org.vvs.valimbavaka.feature.commission.domain;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.UUID;

import org.jspecify.annotations.Nullable;

/**
 * What one level (channel rule, seller, salon service) gives from a date on: a rate in percent and the base it applies
 * to, or {@link #NO_RATE} when the level gives nothing and the next one decides.
 *
 * @param ruleId channel rule the rate comes from, {@code null} for the other levels
 */
public record CommissionRateTerms(
        @Nullable BigDecimal rate,
        @Nullable CommissionBase base,
        @Nullable UUID ruleId) {

    public static final CommissionRateTerms NO_RATE = new CommissionRateTerms(null, null, null);

    private static final int RATE_SCALE = 2;

    /** Rate of a seller or of a salon service: it applies to the revenue. */
    public static CommissionRateTerms onRevenue(@Nullable BigDecimal rate) {
        return rate == null ? NO_RATE : new CommissionRateTerms(scaled(rate), CommissionBase.REVENUE, null);
    }

    public static CommissionRateTerms ofRule(CommissionRule rule) {
        return new CommissionRateTerms(scaled(rule.getRate()), rule.getBase(), rule.getId());
    }

    private static BigDecimal scaled(BigDecimal rate) {
        return rate.setScale(RATE_SCALE, RoundingMode.HALF_UP);
    }
}
