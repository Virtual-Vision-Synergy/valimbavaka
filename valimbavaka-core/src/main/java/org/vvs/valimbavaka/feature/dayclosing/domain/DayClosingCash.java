package org.vvs.valimbavaka.feature.dayclosing.domain;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

import org.jspecify.annotations.Nullable;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import org.vvs.valimbavaka.shared.domain.BaseEntity;

/**
 * Evening cash of one location for a business day (JR-06). The expected cash and the other payment methods come from
 * the sales: they follow each count, then stay frozen once the day is locked. The counted amount is {@code null} for
 * a location that expected no cash and was not counted: it is never invented. The day and the location are referenced
 * by id.
 */
@Entity
@Table(name = "day_closing_cash")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class DayClosingCash extends BaseEntity {

    @Column(name = "business_day_id", nullable = false, updatable = false)
    private UUID businessDayId;

    @Column(name = "location_id", nullable = false, updatable = false)
    private UUID locationId;

    @Column(name = "expected_amount", nullable = false, precision = 19, scale = 2)
    private BigDecimal expectedAmount;

    @Column(name = "other_methods_amount", nullable = false, precision = 19, scale = 2)
    private BigDecimal otherMethodsAmount;

    /** Cash expenses already taken off the expected amount (DEP-01). */
    @Column(name = "expenses_amount", nullable = false, precision = 19, scale = 2)
    private BigDecimal expensesAmount;

    /** Cash handed over during the day, already taken off the expected amount too (DEP-02). */
    @Column(name = "withdrawals_amount", nullable = false, precision = 19, scale = 2)
    private BigDecimal withdrawalsAmount;

    /** Change found in the till in the morning, part of the expected amount. */
    @Column(name = "opening_float_amount", nullable = false, precision = 19, scale = 2)
    private BigDecimal openingFloatAmount;

    @Column(name = "counted_amount", precision = 19, scale = 2)
    private @Nullable BigDecimal countedAmount;

    /** Part of the counted cash kept in the till as float (JR-12): all of it unless the seller said otherwise. */
    @Column(name = "float_left_amount", precision = 19, scale = 2)
    private @Nullable BigDecimal floatLeftAmount;

    /** Rest of the counted cash, to hand over (JR-12). It belongs to the till until a withdrawal records it. */
    @Column(name = "to_hand_over_amount", nullable = false, precision = 19, scale = 2)
    private BigDecimal toHandOverAmount = BigDecimal.ZERO;

    /** Explanation of the gap. */
    @Column(name = "note", length = 300)
    private @Nullable String note;

    @Column(name = "counted_at")
    private @Nullable Instant countedAt;

    @Column(name = "counted_by")
    private @Nullable UUID countedBy;

    /** Cash of a location, not counted yet. */
    public static DayClosingCash create(UUID businessDayId, UUID locationId, CashTotals totals) {
        var cash = new DayClosingCash();
        cash.businessDayId = businessDayId;
        cash.locationId = locationId;
        cash.freeze(totals);
        return cash;
    }

    /**
     * A new count replaces the previous one, author and time included.
     *
     * @param totals what the till should hold now
     * @return false when the same count is sent again (offline replay): nothing changes
     */
    public boolean count(CashCount count, CashTotals totals) {
        settle(totals);
        var text = count.amount().compareTo(totals.expected()) == 0 ? null : count.note();
        if (countedAmount != null && !movedFrom(totals) && sameAs(count, text)) {
            return false;
        }
        countedAmount = count.amount();
        floatLeftAmount = count.kept();
        toHandOverAmount = count.amount().subtract(count.kept());
        note = text;
        countedAt = count.at();
        countedBy = count.author().userId();
        freeze(totals);
        return true;
    }

    /**
     * Takes the cash handed over since the count off the counted amount, first from what was to hand over: the till is
     * not counted again. A count already short of that much was made after the cash had left: it is left as is, and
     * reads as moved.
     */
    public void settle(CashTotals totals) {
        var handedOver = totals.withdrawals().subtract(withdrawalsAmount);
        if (countedAmount == null
                || handedOver.signum() <= 0
                || !sameAmount(expectedAmount.subtract(handedOver), totals.expected())) {
            return;
        }
        var left = countedAmount.subtract(handedOver);
        if (left.signum() < 0
                || left.compareTo(expectedAmount.subtract(handedOver).subtract(handedOver)) <= 0) {
            return;
        }
        countedAmount = left;
        toHandOverAmount = toHandOverAmount.subtract(handedOver).max(BigDecimal.ZERO);
        floatLeftAmount = left.subtract(toHandOverAmount);
        freeze(totals);
    }

    /** Cash the next day starts with: the float, and what was not handed over yet. */
    public BigDecimal leftForTheNextDay() {
        return floatLeftAmount == null ? BigDecimal.ZERO : floatLeftAmount.add(toHandOverAmount);
    }

    /** State of the till against what it should hold now. */
    public ClosingCountStatus status(CashTotals totals) {
        if (countedAmount == null) {
            return ClosingCountStatus.NOT_COUNTED;
        }
        if (movedFrom(totals)) {
            return ClosingCountStatus.MOVED;
        }
        if (sameAmount(countedAmount, expectedAmount)) {
            return ClosingCountStatus.MATCHED;
        }
        return note == null ? ClosingCountStatus.UNEXPLAINED : ClosingCountStatus.EXPLAINED;
    }

    /** True when the cash is counted and differs from the expected amount. */
    public boolean hasGap() {
        return countedAmount != null && !sameAmount(countedAmount, expectedAmount);
    }

    private boolean movedFrom(CashTotals totals) {
        return !sameAmount(expectedAmount, totals.expected());
    }

    private boolean sameAs(CashCount count, @Nullable String text) {
        return sameAmount(countedAmount, count.amount())
                && sameAmount(floatLeftAmount, count.kept())
                && Objects.equals(note, text);
    }

    private static boolean sameAmount(@Nullable BigDecimal saved, @Nullable BigDecimal sent) {
        return saved == null || sent == null ? saved == sent : saved.compareTo(sent) == 0;
    }

    /** Amounts computed from the sales and the expenses at this moment; the lock of the day is the last call. */
    public void freeze(CashTotals totals) {
        expectedAmount = totals.expected();
        otherMethodsAmount = totals.otherMethods();
        expensesAmount = totals.expenses();
        withdrawalsAmount = totals.withdrawals();
        openingFloatAmount = totals.openingFloat();
    }

    /** The amounts as saved. */
    public CashTotals totals() {
        var received = expectedAmount.add(expensesAmount).add(withdrawalsAmount).subtract(openingFloatAmount);
        return new CashTotals(openingFloatAmount, received, otherMethodsAmount, expensesAmount, withdrawalsAmount);
    }
}
