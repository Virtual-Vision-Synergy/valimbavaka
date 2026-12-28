package org.vvs.valimbavaka.feature.commission.domain;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;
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
 * Commission earned by a seller on a sale or a salon service (COM-02), computed once when the operation is recorded:
 * base amount × rate, rounded half up to the ariary. The operation, the seller, the channel, the service and the rule
 * are referenced by their identifiers, never by a JPA association (D8); the seller's name is frozen.
 */
@Entity
@Table(name = "commissions")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Commission extends BaseEntity {

    private static final int AMOUNT_SCALE = 2;
    private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);

    @Enumerated(EnumType.STRING)
    @Column(name = "source_type", nullable = false, updatable = false, length = 20)
    private CommissionSourceType sourceType;

    @Column(name = "source_id", nullable = false, updatable = false)
    private UUID sourceId;

    @Column(name = "source_number", nullable = false, updatable = false, length = 20)
    private String sourceNumber;

    @Column(name = "seller_id", nullable = false, updatable = false)
    private UUID sellerId;

    @Column(name = "seller_name", nullable = false, updatable = false)
    private String sellerName;

    @Column(name = "sales_channel_id", nullable = false, updatable = false)
    private UUID salesChannelId;

    @Column(name = "salon_service_id", updatable = false)
    private @Nullable UUID salonServiceId;

    @Column(name = "business_date", nullable = false, updatable = false)
    private LocalDate businessDate;

    /** Revenue of the operation (sale total after discounts, price of the service). */
    @Column(name = "revenue", nullable = false, precision = 19, scale = 2)
    private BigDecimal revenue;

    /** Amount the rate applied to: the revenue, or the gross margin (never below zero) for a margin rule. */
    @Column(name = "base_amount", nullable = false, precision = 19, scale = 2)
    private BigDecimal baseAmount;

    @Enumerated(EnumType.STRING)
    @Column(name = "calculation_base", nullable = false, length = 20)
    private CommissionBase base;

    /** Rate in percent, 0 to 100. */
    @Column(name = "rate", nullable = false, precision = 5, scale = 2)
    private BigDecimal rate;

    @Enumerated(EnumType.STRING)
    @Column(name = "rate_source", nullable = false, length = 20)
    private CommissionRateSource rateSource;

    @Column(name = "commission_rule_id")
    private @Nullable UUID ruleId;

    @Column(name = "amount", nullable = false, precision = 19, scale = 2)
    private BigDecimal amount;

    /** Computed on the margin while an article sold has no known purchase cost: that article brings no margin. */
    @Column(name = "is_cost_missing", nullable = false)
    private boolean costMissing;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private CommissionStatus status = CommissionStatus.CALCULATED;

    /** Date the administrator validated the commission (COM-03); kept if the operation is cancelled afterwards. */
    @Column(name = "validated_at")
    private @Nullable Instant validatedAt;

    /** Date the administrator declared settled a commission validated, then cancelled with its operation (COM-08). */
    @Column(name = "settled_at")
    private @Nullable Instant settledAt;

    /** Validated, so maybe already paid, then cancelled with its operation, and not settled with the seller yet. */
    public boolean isToRecover() {
        return status == CommissionStatus.CANCELLED && validatedAt != null && settledAt == null;
    }

    /** The administrator settled it with the seller (kept from her next payout, or never paid). */
    public void settle(Instant at) {
        if (!isToRecover()) {
            throw new IllegalStateException("Seule une commission à récupérer peut être réglée : " + status);
        }
        this.settledAt = at;
    }

    /** The operation was cancelled: the commission is kept for the trace but no longer counts. */
    public void cancel() {
        this.status = CommissionStatus.CANCELLED;
    }

    /** The administrator validates a computed commission for payout; no other status can be validated. */
    public void validate(Instant at) {
        if (status != CommissionStatus.CALCULATED) {
            throw new IllegalStateException("Seule une commission calculée peut être validée : " + status);
        }
        this.status = CommissionStatus.VALIDATED;
        this.validatedAt = at;
    }

    /**
     * A margin rule applies to the revenue minus the purchase cost (zero if the operation was sold below cost); when
     * there is no purchase cost at all (salon service), the rate applies to the revenue and the base says so.
     */
    public static Commission calculate(CommissionSource source, String sellerName, CommissionTerms terms) {
        var commission = new Commission();
        commission.sourceType = source.type();
        commission.sourceId = source.id();
        commission.sourceNumber = source.number();
        commission.sellerId = source.sellerId();
        commission.sellerName = sellerName;
        commission.salesChannelId = source.salesChannelId();
        commission.salonServiceId = source.salonServiceId();
        commission.businessDate = source.businessDate();
        commission.revenue = source.revenue().setScale(AMOUNT_SCALE, RoundingMode.HALF_UP);
        commission.applyTerms(source.purchaseCost(), terms);
        return commission;
    }

    /**
     * Applies the terms in force on the business day to a commission not yet validated (COM-05), with the same
     * computation as {@link #calculate}. The revenue, the operation and the seller never change. Returns whether
     * anything changed: recalculating twice in a row changes nothing the second time.
     */
    public boolean recalculate(@Nullable PurchaseCost purchaseCost, CommissionTerms terms) {
        if (status != CommissionStatus.CALCULATED) {
            throw new IllegalStateException("Seule une commission calculée peut être recalculée : " + status);
        }
        var before = appliedTerms();
        applyTerms(purchaseCost, terms);
        return !before.equals(appliedTerms());
    }

    private List<@Nullable Object> appliedTerms() {
        return Arrays.asList(baseAmount, base, rate, rateSource, ruleId, amount, costMissing);
    }

    private void applyTerms(@Nullable PurchaseCost purchaseCost, CommissionTerms terms) {
        var cost = terms.base() == CommissionBase.MARGIN ? purchaseCost : null;
        if (cost == null) {
            this.base = CommissionBase.REVENUE;
            this.baseAmount = revenue;
        } else {
            this.base = CommissionBase.MARGIN;
            this.baseAmount =
                    revenue.subtract(cost.amount()).max(BigDecimal.ZERO).setScale(AMOUNT_SCALE, RoundingMode.HALF_UP);
        }
        this.costMissing = cost != null && cost.incomplete();
        this.rate = terms.rate().setScale(AMOUNT_SCALE, RoundingMode.HALF_UP);
        this.rateSource = terms.rateSource();
        this.ruleId = terms.ruleId();
        this.amount = baseAmount
                .multiply(rate)
                .divide(HUNDRED, 0, RoundingMode.HALF_UP)
                .setScale(AMOUNT_SCALE, RoundingMode.UNNECESSARY);
    }
}
