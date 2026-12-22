package org.vvs.valimbavaka.feature.expense.dto;

import java.math.BigDecimal;

import org.vvs.valimbavaka.feature.expense.domain.ExpenseCategory;

/** Validated expenses of one category over a period. */
public record ExpenseCategoryTotalRDto(ExpenseCategory category, long count, BigDecimal amount) {}
