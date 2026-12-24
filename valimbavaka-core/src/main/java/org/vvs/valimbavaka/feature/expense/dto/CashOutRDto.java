package org.vvs.valimbavaka.feature.expense.dto;

import java.math.BigDecimal;

/**
 * Cash taken out of one till in a day.
 *
 * @param expenses cash expenses (DEP-01)
 * @param withdrawals cash handed over, not spent (DEP-02)
 */
public record CashOutRDto(BigDecimal expenses, BigDecimal withdrawals) {}
