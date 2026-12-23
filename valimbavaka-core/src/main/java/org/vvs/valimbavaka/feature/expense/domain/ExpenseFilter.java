package org.vvs.valimbavaka.feature.expense.domain;

import java.time.LocalDate;

import org.jspecify.annotations.Nullable;

/** Period (both days included) and optional criteria of the list of expenses; {@code null} = all. */
public record ExpenseFilter(
        LocalDate from,
        LocalDate to,
        @Nullable ExpenseCategory category,
        @Nullable ExpenseStatus status) {}
