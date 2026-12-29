package org.vvs.valimbavaka.feature.expense.domain;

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
 * Internal expense of the shop (DEP-01): a lunch, a taxi, supplies. It moves no stock and is not part of the revenue;
 * paid in cash, it is taken off the cash expected at the closing (JR-06). A validated operation (JNL-02): never
 * updated nor deleted, only cancelled.
 */
@Entity
@Table(name = "expenses")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Expense extends BaseEntity {

    /** Server-assigned number, {@code DEP-0001}, never reused. */
    @Column(name = "number", nullable = false, updatable = false, length = 20)
    private String number;

    @Column(name = "business_date", nullable = false, updatable = false)
    private LocalDate businessDate;

    /** Point of sale whose till pays, referenced by id. */
    @Column(name = "stock_location_id", nullable = false, updatable = false)
    private UUID stockLocationId;

    @Column(name = "amount", nullable = false, updatable = false, precision = 19, scale = 2)
    private BigDecimal amount;

    @Enumerated(EnumType.STRING)
    @Column(name = "category", nullable = false, updatable = false, length = 20)
    private ExpenseCategory category;

    @Enumerated(EnumType.STRING)
    @Column(name = "payment_method", nullable = false, updatable = false, length = 20)
    private ExpensePayment paymentMethod;

    @Column(name = "reason", nullable = false, updatable = false, length = 200)
    private String reason;

    @Column(name = "beneficiary", updatable = false, length = 100)
    private @Nullable String beneficiary;

    @Column(name = "recorded_by_name", nullable = false, updatable = false, length = 201)
    private String recordedByName;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private ExpenseStatus status;

    @Column(name = "cancel_reason", length = 200)
    private @Nullable String cancelReason;

    @Column(name = "cancelled_at")
    private @Nullable Instant cancelledAt;

    /** {@code Idempotency-Key} of the request that entered it, as on a sale; {@code null} without one. */
    @Column(name = "request_key", updatable = false)
    private @Nullable UUID requestKey;

    public static Expense record(String number, ExpenseDraft draft) {
        var content = draft.content();
        var expense = new Expense();
        expense.number = number;
        expense.businessDate = draft.businessDate();
        expense.stockLocationId = draft.stockLocationId();
        expense.amount = content.amount();
        expense.category = content.category();
        expense.paymentMethod = content.paymentMethod();
        expense.reason = content.reason();
        expense.beneficiary = content.beneficiary();
        expense.recordedByName = draft.recordedByName();
        expense.status = ExpenseStatus.VALIDATED;
        return expense;
    }

    /** Keeps the key of the request with the expense: sent again, however late, it finds this one. */
    public Expense enteredBy(@Nullable UUID key) {
        requestKey = key;
        return this;
    }

    /** 409 when it is already cancelled. */
    public void cancel(String motive, Instant at) {
        status.ensureCanCancel();
        status = ExpenseStatus.CANCELLED;
        cancelReason = motive;
        cancelledAt = at;
    }
}
