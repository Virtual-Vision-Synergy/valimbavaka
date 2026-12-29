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

import org.vvs.valimbavaka.core.exception.ConflictException;
import org.vvs.valimbavaka.shared.domain.BaseEntity;

/**
 * Cash taken out of a till and handed to someone, the owner most often (DEP-02). It pays for nothing: the cash expected
 * at the closing goes down (JR-06), the expenses and the net of the day do not move. Recorded by the administrator, it
 * is done at once; prepared by a closing (DEP-04), it waits for the amount received. Never deleted (JNL-02), only
 * cancelled.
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

    /** Who took the cash; for a prepared one, who it is for. */
    @Column(name = "beneficiary", nullable = false, length = 100)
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

    /** When a closing prepared it; {@code null} for one recorded by the administrator. */
    @Column(name = "prepared_at", updatable = false)
    private @Nullable Instant preparedAt;

    /** What was really received; {@code null} as long as it is only prepared. */
    @Column(name = "received_amount", precision = 19, scale = 2)
    private @Nullable BigDecimal receivedAmount;

    @Column(name = "confirmed_by_name", length = 201)
    private @Nullable String confirmedByName;

    @Column(name = "confirmed_at")
    private @Nullable Instant confirmedAt;

    /** Day whose till took the cash back, when it was cancelled after the lock of its own day. */
    @Column(name = "returned_on")
    private @Nullable LocalDate returnedOn;

    /** {@code Idempotency-Key} of the request that entered it, as on a sale; {@code null} without one. */
    @Column(name = "request_key", updatable = false)
    private @Nullable UUID requestKey;

    /** Cash already handed over. */
    public static Withdrawal record(String number, WithdrawalDraft draft) {
        var withdrawal = of(number, draft);
        withdrawal.receivedAmount = withdrawal.amount;
        withdrawal.status = WithdrawalStatus.VALIDATED;
        return withdrawal;
    }

    /** Cash put aside by a closing, to hand over (DEP-04). */
    public static Withdrawal prepare(String number, WithdrawalDraft draft, Instant at) {
        var withdrawal = of(number, draft);
        withdrawal.preparedAt = at;
        withdrawal.status = WithdrawalStatus.PREPARED;
        return withdrawal;
    }

    private static Withdrawal of(String number, WithdrawalDraft draft) {
        var content = draft.content();
        var withdrawal = new Withdrawal();
        withdrawal.number = number;
        withdrawal.businessDate = draft.businessDate();
        withdrawal.stockLocationId = draft.stockLocationId();
        withdrawal.amount = content.amount();
        withdrawal.reason = content.reason();
        withdrawal.beneficiary = content.beneficiary();
        withdrawal.recordedByName = draft.recordedByName();
        return withdrawal;
    }

    /** Keeps the key of the request with the withdrawal: sent again, however late, it finds this one. */
    public Withdrawal enteredBy(@Nullable UUID key) {
        requestKey = key;
        return this;
    }

    /** 409 unless it is prepared. */
    public void confirm(WithdrawalReceipt receipt) {
        status.ensureCanConfirm();
        status = WithdrawalStatus.VALIDATED;
        receivedAmount = receipt.received();
        beneficiary = receipt.beneficiary();
        confirmedByName = receipt.confirmedByName();
        confirmedAt = receipt.at();
    }

    /**
     * Amount typed wrong at the confirmation (DEP-05), even once its day is closed: no till depends on it. 409 unless
     * it was prepared then confirmed; one recorded directly already lowered the expected cash of its day.
     */
    public void correctReceived(BigDecimal received) {
        status.ensureCanCorrect();
        if (preparedAt == null) {
            throw new ConflictException("Ce décaissement a été saisi directement : annulez-le tant que sa journée est"
                    + " ouverte, puis refaites-le.");
        }
        receivedAmount = received;
    }

    /**
     * 409 when it is already cancelled.
     *
     * @param returnDay day whose till takes the cash back; {@code null} when its own day is still open
     */
    public void cancel(String motive, Instant at, @Nullable LocalDate returnDay) {
        status.ensureCanCancel();
        returnedOn = returnDay;
        status = WithdrawalStatus.CANCELLED;
        cancelReason = motive;
        cancelledAt = at;
    }
}
