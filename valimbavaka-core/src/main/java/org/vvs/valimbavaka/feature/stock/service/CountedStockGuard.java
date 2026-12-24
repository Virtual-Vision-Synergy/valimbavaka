package org.vvs.valimbavaka.feature.stock.service;

import java.util.Collection;
import java.util.UUID;

/**
 * Protects the stock counted by the evening closing (JR-10). Implemented by the business day, which depends on the
 * stock: the stock only knows this port.
 */
public interface CountedStockGuard {

    /**
     * 409 if today is closed and one of the locations is a point of sale (any location but the warehouse): its stock
     * was counted, a chosen movement waits for the next day. Goods that come back, whatever the hour, do not go
     * through this guard. Nothing is refused while today is open or not opened yet. The day stays locked in reading
     * until the end of the transaction: a closing running at the same time waits.
     *
     * @param advice what to do instead, end of the message: {@code enregistrez ce transfert demain}
     */
    void requireStillOpen(Collection<UUID> locationIds, String advice);
}
