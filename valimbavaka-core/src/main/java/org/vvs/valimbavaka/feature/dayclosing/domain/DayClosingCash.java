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

    /** Change found in the till in the morning, part of the expected amount. */
    @Column(name = "opening_float_amount", nullable = false, precision = 19, scale = 2)
    private BigDecimal openingFloatAmount;

    @Column(name = "counted_amount", precision = 19, scale = 2)
    private @Nullable BigDecimal countedAmount;

    /** Part of the counted amount that stays in the till: the opening float of the next day. */
    @Column(name = "float_left_amount", precision = 19, scale = 2)
    private @Nullable BigDecimal floatLeftAmount;

    /** Explanation of the gap. */
    @Column(name = "note", length = 300)
    private @Nullable String note;

    /** False while a blind count with a gap waits for the second count (JR-09). */
    @Column(name = "confirmed", nullable = false)
    private boolean confirmed = true;

    /** First gap shown to a user who counts blind; kept even when it disappears later. */
    @Column(name = "seen_gap", precision = 19, scale = 2)
    private @Nullable BigDecimal seenGap;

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
     * A new count replaces the previous one, author and time included. Against an expected amount that changed since,
     * it is a first count again.
     *
     * @param totals what the till should hold now
     * @return false when the same count is sent again (offline replay): nothing changes
     */
    public boolean count(CashCount count, CashTotals totals) {
        var blind = count.author().blind();
        var first = countedAmount == null || movedFrom(totals);
        var confirms = !first && blind && status(totals) == ClosingCountStatus.RECOUNT;
        var gap = count.amount().subtract(totals.expected());
        // The gap was not shown yet: an explanation would be a guess
        var shown = !blind || (!first && !confirms);
        var text = gap.signum() != 0 && shown ? count.note() : null;
        if (!first && !confirms && sameAs(count, text)) {
            return false;
        }
        countedAmount = count.amount();
        floatLeftAmount = count.floatLeft();
        note = text;
        confirmed = !first || !blind;
        if (blind && confirmed && gap.signum() != 0 && seenGap == null) {
            seenGap = gap;
        }
        countedAt = count.at();
        countedBy = count.author().userId();
        freeze(totals);
        return true;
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
        if (note != null) {
            return ClosingCountStatus.EXPLAINED;
        }
        return confirmed ? ClosingCountStatus.UNEXPLAINED : ClosingCountStatus.RECOUNT;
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
                && sameAmount(floatLeftAmount, count.floatLeft())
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
        openingFloatAmount = totals.openingFloat();
    }

    /** The amounts as saved. */
    public CashTotals totals() {
        var received = expectedAmount.add(expensesAmount).subtract(openingFloatAmount);
        return new CashTotals(openingFloatAmount, received, otherMethodsAmount, expensesAmount);
    }
}
