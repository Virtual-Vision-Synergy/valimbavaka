package org.vvs.valimbavaka.feature.expense.repository;

import java.math.BigDecimal;
import java.util.UUID;

/** Cash the expenses and the withdrawals of a day took out of the till of one location. */
public record CashExpenseTotal(UUID stockLocationId, BigDecimal expenses, BigDecimal withdrawals) {}
