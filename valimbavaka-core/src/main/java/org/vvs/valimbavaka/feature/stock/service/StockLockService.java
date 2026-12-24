package org.vvs.valimbavaka.feature.stock.service;

import java.util.Collection;

import org.vvs.valimbavaka.feature.stock.domain.StockKey;

/** Locks taken before an operation that records several groups of movements (STK-07). */
public interface StockLockService {

    /**
     * Locks every given stock until the end of the caller's transaction, always in the same order: two operations on
     * the same stocks wait for each other instead of blocking each other. The movements take the same locks again.
     */
    void lockAll(Collection<StockKey> keys);
}
