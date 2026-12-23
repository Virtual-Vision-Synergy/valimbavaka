package org.vvs.valimbavaka.feature.dayclosing.domain;

import java.math.BigDecimal;
import java.time.Instant;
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

    @Column(name = "counted_amount", precision = 19, scale = 2)
    private @Nullable BigDecimal countedAmount;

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
     * @return false when the same amount is sent again (offline replay): nothing changes
     */
    public boolean count(CashCount count) {
        if (countedAmount != null && countedAmount.compareTo(count.amount()) == 0) {
            return false;
        }
        countedAmount = count.amount();
        countedAt = count.at();
        countedBy = count.by();
        return true;
    }

    /** Amounts computed from the sales and the expenses at this moment; the lock of the day is the last call. */
    public void freeze(CashTotals totals) {
        expectedAmount = totals.expected();
        otherMethodsAmount = totals.otherMethods();
        expensesAmount = totals.expenses();
    }

    /** The three amounts as saved. */
    public CashTotals totals() {
        return new CashTotals(expectedAmount.add(expensesAmount), otherMethodsAmount, expensesAmount);
    }
}
