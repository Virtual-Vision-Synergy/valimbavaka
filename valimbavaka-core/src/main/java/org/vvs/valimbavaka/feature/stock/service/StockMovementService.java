package org.vvs.valimbavaka.feature.stock.service;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

import org.vvs.valimbavaka.feature.stock.domain.StockMovementCommand;
import org.vvs.valimbavaka.feature.stock.domain.StockPlace;
import org.vvs.valimbavaka.feature.stock.dto.StockBalanceRDto;
import org.vvs.valimbavaka.feature.stock.dto.StockMovementRDto;
import org.vvs.valimbavaka.shared.dto.PageQuery;
import org.vvs.valimbavaka.shared.dto.PageResponse;

/**
 * The only way to change a stock (STK-01). Business features call it from their own transaction: a transfer
 * records two movements (out of the source, into the destination) and either both are kept or none.
 */
public interface StockMovementService {

    /**
     * Records one typed movement and traces it in the journal. 404 if the article is unknown, 422 if the
     * location is unknown or inactive, if the quantity does not fit the type (zero, wrong sign, more than 3
     * decimals), 409 if the location would end up with a negative stock. Must be called in a transaction.
     */
    StockMovementRDto record(StockMovementCommand command);

    /**
     * Records the movements of one business operation, in order (a transfer: out of the origin, into the
     * destination, for each article). The locks of every article and location are taken first, in a stable order,
     * so that two operations crossing the same locations never deadlock. Same errors as {@link #record}; the
     * first refused movement fails the whole call. Must be called in a transaction.
     */
    List<StockMovementRDto> recordAll(List<StockMovementCommand> commands);

    /**
     * Takes at once, in a stable order, the locks of several operations of one transaction (JR-01: one transfer per
     * destination). Without it each operation would take its own, and could deadlock with another one. The locks are
     * reentrant: {@link #recordAll} takes them again at no risk. Must be called in a transaction.
     */
    void lock(Collection<StockPlace> places);

    /**
     * What the movements of one business operation, corrections included, left in each article and location: the
     * quantities to take back to reverse it. Zero quantities are left out.
     */
    List<StockBalanceRDto> getBalancesOf(UUID referenceId);

    /** The {@code limit} most recent movements of one article, all locations (ART-06); empty if it never moved. */
    List<StockMovementRDto> getRecentMovements(UUID articleId, int limit);

    /**
     * Every movement of one article, all locations, page by page (SYS-15); page and size are used, the order is
     * fixed: most recent first.
     */
    PageResponse<StockMovementRDto> getMovements(UUID articleId, PageQuery query);
}
