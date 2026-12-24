package org.vvs.valimbavaka.feature.withdrawal.domain;

import java.math.BigDecimal;
import java.time.Instant;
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
 * Cash taken out of a till and handed to someone, the owner most often (DEP-02). It pays for nothing: the cash expected
 * at the closing goes down (JR-06), the expenses and the net of the day do not move. A validated operation (JNL-02):
 * never updated nor deleted, only cancelled.
 */
@Entity
@Table(name = "withdrawals")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Withdrawal extends BaseEntity {

    /** Server-assigned number, {@code DEC-0001}, never reused. */
    @Column(name = "number", nullable = false, updatable = false, length = 20)
    private String number;

    @Column(name = "business_date", nullable = false, updatable = false)
    private LocalDate businessDate;

    /** Point of sale whose till gives the cash, referenced by id. */
    @Column(name = "stock_location_id", nullable = false, updatable = false)
    private UUID stockLocationId;

    @Column(name = "amount", nullable = false, updatable = false, precision = 19, scale = 2)
    private BigDecimal amount;

    /** Who took the cash. */
    @Column(name = "beneficiary", nullable = false, updatable = false, length = 100)
    private String beneficiary;

    @Column(name = "reason", updatable = false, length = 200)
    private @Nullable String reason;

    @Column(name = "recorded_by_name", nullable = false, updatable = false, length = 201)
    private String recordedByName;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private WithdrawalStatus status;

    @Column(name = "cancel_reason", length = 200)
    private @Nullable String cancelReason;

    @Column(name = "cancelled_at")
    private @Nullable Instant cancelledAt;

    public static Withdrawal record(String number, WithdrawalDraft draft) {
        var content = draft.content();
        var withdrawal = new Withdrawal();
        withdrawal.number = number;
        withdrawal.businessDate = draft.businessDate();
        withdrawal.stockLocationId = draft.stockLocationId();
        withdrawal.amount = content.amount();
        withdrawal.reason = content.reason();
        withdrawal.beneficiary = content.beneficiary();
        withdrawal.recordedByName = draft.recordedByName();
        withdrawal.status = WithdrawalStatus.VALIDATED;
        return withdrawal;
    }

    /** 409 when it is already cancelled. */
    public void cancel(String motive, Instant at) {
        status.ensureCanCancel();
        status = WithdrawalStatus.CANCELLED;
        cancelReason = motive;
        cancelledAt = at;
    }
}
