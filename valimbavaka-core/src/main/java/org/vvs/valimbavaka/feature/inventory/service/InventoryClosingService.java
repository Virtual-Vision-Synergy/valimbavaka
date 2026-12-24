package org.vvs.valimbavaka.feature.inventory.service;

import java.util.UUID;

import org.vvs.valimbavaka.feature.inventory.dto.InventorySessionRDto;

/** Closing of an inventory session (INV-04): the gaps measured by the count are applied to the stock. */
public interface InventoryClosingService {

    /**
     * Applies the gap measured when each article was counted (one {@code INVENTORY} movement each, referencing the
     * session), then closes the session; all in one transaction and traced in the journal. What moved after the count
     * is kept (STK-07). 404 if the session is unknown, 409 if it is no longer in progress or if the stock is now too
     * low for a gap, 422 if a line is not counted or a gap has no reason.
     */
    InventorySessionRDto closeSession(UUID sessionId);

    /**
     * Gives up a session in progress: no stock movement, the counts already typed are kept for the history, and the
     * articles can be sold again. Traced in the journal. 404 if the session is unknown, 409 if it is no longer in
     * progress.
     */
    InventorySessionRDto cancelSession(UUID sessionId);
}
