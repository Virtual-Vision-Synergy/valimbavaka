package org.vvs.valimbavaka.feature.dayclosing.dto;

import java.math.BigDecimal;
import java.util.UUID;

/** Gap of one article in one location, as frozen by its evening count: counted minus theoretical quantity (JR-06). */
public record ClosingGapRDto(UUID articleId, BigDecimal units) {}
