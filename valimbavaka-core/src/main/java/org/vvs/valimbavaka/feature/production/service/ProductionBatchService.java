package org.vvs.valimbavaka.feature.production.service;

import java.util.List;
import java.util.UUID;

import org.jspecify.annotations.Nullable;

import org.vvs.valimbavaka.feature.production.domain.ProductionBatchStatus;
import org.vvs.valimbavaka.feature.production.dto.ProductionBatchRDto;
import org.vvs.valimbavaka.feature.production.dto.ProductionBatchWDto;
import org.vvs.valimbavaka.shared.dto.PageQuery;
import org.vvs.valimbavaka.shared.dto.PageResponse;

/** Production batches: creation (PRD-01), start (PRD-03) and completion with its stock movements (PRD-02). */
public interface ProductionBatchService {

    /** Most recent first by default; search on the number, null status = all. */
    PageResponse<ProductionBatchRDto> getBatches(PageQuery query, @Nullable ProductionBatchStatus status);

    ProductionBatchRDto getBatchById(UUID batchId);

    /** The {@code limit} most recent batches producing the article or consuming it as an input (ART-06). */
    List<ProductionBatchRDto> getRecentBatchesOf(UUID articleId, int limit);

    /**
     * Plans a batch: output must be an active finished product, inputs active raw materials or semi-finished
     * articles (each at most once), the operator an active seller. Traced in the journal; the stock does not move.
     *
     * @throws org.vvs.valimbavaka.core.exception.NotFoundException if an article is unknown
     * @throws org.vvs.valimbavaka.core.exception.BusinessException if a rule above is broken (422)
     */
    ProductionBatchRDto createBatch(ProductionBatchWDto request);

    /**
     * Starts a planned batch (PRD-03): status IN_PROGRESS, traced in the journal; the stock does not move.
     *
     * @throws org.vvs.valimbavaka.core.exception.NotFoundException if the batch is unknown
     * @throws org.vvs.valimbavaka.core.exception.ConflictException if already in progress or completed (409)
     */
    ProductionBatchRDto startBatch(UUID batchId);

    /**
     * Completes a planned or in-progress batch (PRD-02) in one transaction: input costs frozen, one outgoing PRODUCTION
     * movement per input and one incoming movement for the output in the warehouse ({@code referenceId} = batch id),
     * status COMPLETED, traced in the journal. Any refused movement rolls back everything.
     *
     * @throws org.vvs.valimbavaka.core.exception.NotFoundException if the batch is unknown
     * @throws org.vvs.valimbavaka.core.exception.ConflictException if already completed or if the stock is short (409)
     * @throws org.vvs.valimbavaka.core.exception.BusinessException if the warehouse is unknown or inactive (422)
     */
    ProductionBatchRDto completeBatch(UUID batchId);

    /**
     * Plans then completes a batch in the same transaction ("Valider le lot" of the screen, also usable offline as a
     * single request): same rules as {@link #createBatch} then {@link #completeBatch}; nothing is kept on refusal.
     */
    ProductionBatchRDto createCompletedBatch(ProductionBatchWDto request);

    /**
     * Cancels a batch completed by mistake (STK-07) in one transaction: the output leaves the warehouse, the inputs
     * come back, status CANCELLED, reason traced in the journal.
     *
     * @throws org.vvs.valimbavaka.core.exception.NotFoundException if the batch is unknown
     * @throws org.vvs.valimbavaka.core.exception.ConflictException if the batch is not completed or if its output is
     *     no longer whole in the warehouse (409)
     */
    ProductionBatchRDto cancelBatch(UUID batchId, String reason);
}
