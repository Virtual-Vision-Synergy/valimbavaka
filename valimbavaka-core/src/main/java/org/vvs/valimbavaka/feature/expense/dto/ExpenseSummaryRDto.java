package org.vvs.valimbavaka.feature.expense.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * Validated expenses of a period (DEP-01), cancelled ones left out: total, part paid in cash, and total of each
 * category having at least one, the highest first. {@code withdrawn} is the cash handed over (DEP-02), in none of the
 * other figures.
 */
public record ExpenseSummaryRDto(
        LocalDate from,
        LocalDate to,
        long count,
        BigDecimal total,
        BigDecimal cashTotal,
        BigDecimal withdrawn,
        List<ExpenseCategoryTotalRDto> categories) {}
