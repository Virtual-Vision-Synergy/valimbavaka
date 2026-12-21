package org.vvs.valimbavaka.feature.commission.domain;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;

import org.jspecify.annotations.Nullable;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import org.vvs.valimbavaka.shared.domain.BaseEntity;

/**
 * Dated rate of one level (COM-05): in force from {@code effectiveFrom} until the next period of the same target. The
 * target is a sales channel, a seller or a salon service, by its identifier. One period per target and date.
 */
@Entity
@Table(name = "commission_rate_periods")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class CommissionRatePeriod extends BaseEntity {

    /** Start of the rates known when the history was created: before any sale. */
    public static final LocalDate ORIGIN = LocalDate.of(2000, 1, 1);

    @Enumerated(EnumType.STRING)
    @Column(name = "origin", nullable = false, updatable = false, length = 20)
    private CommissionRateSource origin;

    @Column(name = "target_id", nullable = false, updatable = false)
    private UUID targetId;

    @Column(name = "effective_from", nullable = false, updatable = false)
    private LocalDate effectiveFrom;

    /** Rate in percent, 0 to 100; {@code null} = no rate at this level from this date on. */
    @Column(name = "rate", precision = 5, scale = 2)
    private @Nullable BigDecimal rate;

    @Enumerated(EnumType.STRING)
    @Column(name = "calculation_base", length = 20)
    private @Nullable CommissionBase base;

    @Column(name = "commission_rule_id")
    private @Nullable UUID ruleId;

    public static CommissionRatePeriod starting(
            CommissionRateSource origin, UUID targetId, LocalDate effectiveFrom, CommissionRateTerms terms) {
        var period = new CommissionRatePeriod();
        period.origin = origin;
        period.targetId = targetId;
        period.effectiveFrom = effectiveFrom;
        period.replaceTerms(terms);
        return period;
    }

    /** Replaces the rate of the period and reports whether anything changed. */
    public boolean replaceTerms(CommissionRateTerms terms) {
        if (terms.equals(terms())) {
            return false;
        }
        this.rate = terms.rate();
        this.base = terms.base();
        this.ruleId = terms.ruleId();
        return true;
    }

    public CommissionRateTerms terms() {
        return new CommissionRateTerms(rate, base, ruleId);
    }
}
