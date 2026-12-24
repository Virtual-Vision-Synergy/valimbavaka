package org.vvs.valimbavaka.feature.stock.domain;

import java.util.UUID;

/** Stock of one article in one location: what a movement locks. */
public record StockKey(UUID articleId, UUID locationId) {}
