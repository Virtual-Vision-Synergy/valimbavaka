package org.vvs.valimbavaka.feature.stock.repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Query;

import org.vvs.valimbavaka.feature.stock.domain.SupplierReceipt;
import org.vvs.valimbavaka.shared.operation.OperationRepository;

/** Supplier receipts (STK-06): no delete, an error is corrected by a reversal (JNL-02). */
public interface SupplierReceiptRepository extends OperationRepository<SupplierReceipt, UUID> {

    /** Number of the next receipt ({@code REC-000001}); a rolled back transaction leaves a gap. */
    @Query(value = "select nextval('supplier_receipt_number_seq')", nativeQuery = true)
    long nextNumber();

    Optional<SupplierReceipt> findByRequestKey(UUID requestKey);

    Page<SupplierReceipt> findAll(Pageable pageable);

    /** Unit cost of the last validated receipt of each article; a reversed receipt or a line at zero does not count. */
    @Query("""
            select new org.vvs.valimbavaka.feature.stock.repository.ArticleUnitCost(l.articleId, l.unitCost)
            from SupplierReceipt r join r.lines l
            where r.status = org.vvs.valimbavaka.shared.operation.OperationStatus.VALIDATED
              and l.articleId in :articleIds
              and l.quantity > 0
              and not exists (
                  select 1 from SupplierReceipt later join later.lines ll
                  where later.status = org.vvs.valimbavaka.shared.operation.OperationStatus.VALIDATED
                    and ll.articleId = l.articleId
                    and ll.quantity > 0
                    and (later.createdAt > r.createdAt
                         or (later.createdAt = r.createdAt and later.number > r.number)))
            """)
    List<ArticleUnitCost> findLastUnitCosts(Collection<UUID> articleIds);
}
