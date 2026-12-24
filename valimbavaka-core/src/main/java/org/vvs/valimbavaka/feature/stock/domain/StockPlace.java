package org.vvs.valimbavaka.feature.stock.domain;

import java.util.UUID;

/** An article in a location: what a balance is about, and what a movement locks. */
public record StockPlace(UUID articleId, UUID locationId) {

    /** Key of its lock, also the order in which several locks are taken. */
    public String lockKey() {
        return articleId + ":" + locationId;
    }
}
