package org.vvs.valimbavaka.feature.dayclosing.domain;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Objects;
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
 * Gap found by the lock of a day (JR-09), of an article or of the cash of a location ({@code articleId} null), or by
 * the confirmation of a prepared withdrawal ({@code withdrawalId}, DEP-04): prepared, then received. What was counted
 * and said never changes; the administrator only adds the decision, or corrects the amount received (DEP-05). A gap that a user saw and that a later count
 * removed is kept too, with {@code counted} equal to {@code expected}.
 */
@Entity
@Table(name = "closing_gaps")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ClosingGap extends BaseEntity {

    @Column(name = "business_day_id", nullable = false, updatable = false)
    private UUID businessDayId;

    @Column(name = "business_date", nullable = false, updatable = false)
    private LocalDate businessDate;

    @Column(name = "location_id", nullable = false, updatable = false)
    private UUID locationId;

    @Column(name = "article_id", updatable = false)
    private @Nullable UUID articleId;

    /** Withdrawal prepared for one amount and received for another, referenced by id. */
    @Column(name = "withdrawal_id", updatable = false)
    private @Nullable UUID withdrawalId;

    @Column(name = "expected", nullable = false, updatable = false, precision = 19, scale = 3)
    private BigDecimal expected;

    @Column(name = "counted", nullable = false, precision = 19, scale = 3)
    private BigDecimal counted;

    /** Only on the gaps of the blind counts of 24/12/2026 (JR-09); no longer written since JR-11. */
    @Column(name = "seen_gap", updatable = false, precision = 19, scale = 3)
    private @Nullable BigDecimal seenGap;

    /** Signed value of the gap in ariary, at the selling price for an article. */
    @Column(name = "value_amount", nullable = false, precision = 19, scale = 2)
    private BigDecimal valueAmount;

    @Enumerated(EnumType.STRING)
    @Column(name = "reason", updatable = false, length = 30)
    private @Nullable ClosingGapReason reason;

    @Column(name = "note", updatable = false, length = 300)
    private @Nullable String note;

    @Column(name = "counted_by", updatable = false)
    private @Nullable UUID countedBy;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private ClosingGapStatus status;

    @Enumerated(EnumType.STRING)
    @Column(name = "final_reason", length = 30)
    private @Nullable ClosingGapReason finalReason;

    @Column(name = "review_note", length = 300)
    private @Nullable String reviewNote;

    @Column(name = "reviewed_at")
    private @Nullable Instant reviewedAt;

    @Column(name = "reviewed_by")
    private @Nullable UUID reviewedBy;

    /** @param price selling price of the article */
    public static ClosingGap ofArticle(ClosedDay day, DayClosingCount count, BigDecimal price) {
        var gap = of(day, count.getLocationId(), count.getTheoreticalQuantity(), count.getCountedQuantity());
        gap.articleId = count.getArticleId();
        gap.valueAmount = gap.units().multiply(price);
        gap.reason = count.getReason();
        gap.note = count.getNote();
        gap.countedBy = count.getCountedBy();
        return gap;
    }

    /** The cash must be counted. */
    public static ClosingGap ofCash(ClosedDay day, DayClosingCash cash) {
        var counted = Objects.requireNonNull(cash.getCountedAmount());
        var gap = of(day, cash.getLocationId(), cash.getExpectedAmount(), counted);
        gap.valueAmount = gap.units();
        gap.note = cash.getNote();
        gap.countedBy = cash.getCountedBy();
        return gap;
    }

    /** The amounts must differ. */
    public static ClosingGap ofHandOver(ClosedDay day, HandOver handOver) {
        var gap = of(day, handOver.locationId(), handOver.prepared(), handOver.received());
        gap.withdrawalId = handOver.withdrawalId();
        gap.valueAmount = gap.units();
        gap.note = "Décaissement " + handOver.number();
        gap.countedBy = handOver.preparedBy();
        return gap;
    }

    private static ClosingGap of(ClosedDay day, UUID locationId, BigDecimal expected, BigDecimal counted) {
        var gap = new ClosingGap();
        gap.businessDayId = day.id();
        gap.businessDate = day.date();
        gap.locationId = locationId;
        gap.expected = expected;
        gap.counted = counted;
        gap.status = ClosingGapStatus.TO_REVIEW;
        return gap;
    }

    /** Counted minus expected: units of an article, ariary for the cash. */
    public BigDecimal units() {
        return counted.subtract(expected);
    }

    /** Amount received typed wrong (DEP-05): the decision was about another amount, it is to take again. */
    public void correctReceived(BigDecimal received) {
        counted = received;
        valueAmount = units();
        status = ClosingGapStatus.TO_REVIEW;
        finalReason = null;
        reviewNote = null;
        reviewedAt = null;
        reviewedBy = null;
    }

    /** The decision; a new one replaces it. */
    public void review(ClosingGapReview review) {
        status = ClosingGapStatus.REVIEWED;
        finalReason = review.reason();
        reviewNote = review.note();
        reviewedAt = review.at();
        reviewedBy = review.by();
    }
}
