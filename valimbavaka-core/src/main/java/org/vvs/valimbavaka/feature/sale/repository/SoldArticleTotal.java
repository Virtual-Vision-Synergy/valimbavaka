package org.vvs.valimbavaka.feature.sale.repository;

import java.math.BigDecimal;
import java.util.UUID;

/** Quantity and net amount of one article over the sales, or the returns, of a day. */
public record SoldArticleTotal(UUID articleId, BigDecimal quantity, BigDecimal amount) {}
