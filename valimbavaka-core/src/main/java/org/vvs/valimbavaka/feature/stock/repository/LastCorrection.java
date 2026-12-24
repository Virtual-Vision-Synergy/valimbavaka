package org.vvs.valimbavaka.feature.stock.repository;

import java.time.Instant;
import java.util.UUID;

/** Date of the last {@code INVENTORY} movement of an article in one location (STK-07). */
public record LastCorrection(UUID articleId, Instant occurredAt) {}
