package org.vvs.valimbavaka.feature.expense.repository;

import java.math.BigDecimal;

import org.vvs.valimbavaka.feature.expense.domain.ExpenseCategory;
import org.vvs.valimbavaka.feature.expense.domain.ExpensePayment;

/** Validated expenses of one category paid with one method. */
public record ExpenseTotal(ExpenseCategory category, ExpensePayment paymentMethod, long count, BigDecimal amount) {}
