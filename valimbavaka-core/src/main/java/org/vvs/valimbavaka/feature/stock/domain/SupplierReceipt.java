package org.vvs.valimbavaka.feature.stock.domain;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OrderColumn;
import jakarta.persistence.Table;

import org.hibernate.annotations.BatchSize;
import org.jspecify.annotations.Nullable;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import org.vvs.valimbavaka.core.exception.BusinessException;
import org.vvs.valimbavaka.core.exception.NotFoundException;
import org.vvs.valimbavaka.shared.domain.BaseEntity;
import org.vvs.valimbavaka.shared.operation.OperationStatus;

/**
 * Receipt of a supplier delivery (STK-06): the stock enters through one {@code RECEIPT} movement per line,
 * referencing this receipt. A validated receipt is never deleted (JNL-02): an error is corrected by a reversal,
 * which records the inverse movements and marks it {@link OperationStatus#REVERSED}, or by the correction of one line
 * (STK-07).
 */
@Entity
@Table(name = "supplier_receipts")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class SupplierReceipt extends BaseEntity {

    @Column(name = "number", nullable = false, updatable = false, length = 20)
    private String number;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private OperationStatus status;

    @Column(name = "supplier_id", nullable = false, updatable = false)
    private UUID supplierId;

    @Column(name = "supplier_name", nullable = false, updatable = false, length = 150)
    private String supplierName;

    @Column(name = "location_id", nullable = false, updatable = false)
    private UUID locationId;

    @Column(name = "restock_order_id", updatable = false)
    private @Nullable UUID restockOrderId;

    @Column(name = "note", updatable = false, length = 500)
    private @Nullable String note;

    /** {@code Idempotency-Key} of the request that entered it, as on a sale; {@code null} without one. */
    @Column(name = "request_key", updatable = false)
    private @Nullable UUID requestKey;

    // Loaded lazily, by batches of pages, to keep the paged list free of N+1 queries.
    @ElementCollection
    @CollectionTable(name = "supplier_receipt_lines", joinColumns = @JoinColumn(name = "supplier_receipt_id"))
    @OrderColumn(name = "line_number")
    @BatchSize(size = 100)
    private List<SupplierReceiptLine> lines = new ArrayList<>();

    /** Validated receipt: the service records the stock movements in the same transaction. */
    public static SupplierReceipt create(String number, SupplierReceiptCommand command) {
        var receipt = new SupplierReceipt();
        receipt.number = number;
        receipt.status = OperationStatus.VALIDATED;
        receipt.supplierId = command.supplierId();
        receipt.supplierName = command.supplierName();
        receipt.locationId = command.locationId();
        receipt.restockOrderId = command.restockOrderId();
        receipt.note = command.note();
        command.lines().forEach(line -> receipt.lines.add(SupplierReceiptLine.of(line)));
        return receipt;
    }

    /** Keeps the key of the request with the receipt: sent again, however late, it finds this one. */
    public SupplierReceipt enteredBy(@Nullable UUID key) {
        requestKey = key;
        return this;
    }

    /**
     * Reversal: the receipt becomes {@link OperationStatus#REVERSED}; the service records the inverse movements.
     *
     * @throws org.vvs.valimbavaka.core.exception.ConflictException if the receipt is already reversed
     */
    public void reverse() {
        status.ensureCanReverse();
        this.status = OperationStatus.REVERSED;
    }

    /**
     * Corrects the quantity or the unit cost of one line (STK-07); the service moves the difference of quantity.
     *
     * @return the line as it was before
     * @throws org.vvs.valimbavaka.core.exception.ConflictException if the receipt is reversed
     * @throws NotFoundException if the article is not in the receipt
     * @throws BusinessException if nothing changes
     */
    public SupplierReceiptLine correct(UUID articleId, BigDecimal quantity, BigDecimal unitCost) {
        status.ensureCanCorrect();
        for (var i = 0; i < lines.size(); i++) {
            var line = lines.get(i);
            if (line.getArticleId().equals(articleId)) {
                if (line.holds(quantity, unitCost)) {
                    throw new BusinessException("La quantité et le coût sont déjà ceux de la réception.");
                }
                lines.set(i, line.corrected(quantity, unitCost));
                return line;
            }
        }
        throw new NotFoundException("Article absent de la réception %s : %s".formatted(number, articleId));
    }

    /** Lines in the order they were entered; only a correction (STK-07) changes them. */
    public List<SupplierReceiptLine> getLines() {
        return List.copyOf(lines);
    }
}
