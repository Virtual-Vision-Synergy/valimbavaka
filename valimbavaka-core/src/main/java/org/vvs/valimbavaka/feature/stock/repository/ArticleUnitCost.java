package org.vvs.valimbavaka.feature.stock.repository;

import java.math.BigDecimal;
import java.util.UUID;

/** Unit cost paid for an article on its last validated supplier receipt. */
public record ArticleUnitCost(UUID articleId, BigDecimal unitCost) {}
