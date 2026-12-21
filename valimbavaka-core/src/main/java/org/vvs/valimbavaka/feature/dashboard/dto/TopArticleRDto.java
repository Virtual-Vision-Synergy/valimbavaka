package org.vvs.valimbavaka.feature.dashboard.dto;

import java.math.BigDecimal;
import java.util.UUID;

/** One of the best-selling articles of the month (DSH-01), quantity and turnover net of the credit notes. */
public record TopArticleRDto(UUID articleId, String code, String name, BigDecimal quantity, BigDecimal revenue) {}
