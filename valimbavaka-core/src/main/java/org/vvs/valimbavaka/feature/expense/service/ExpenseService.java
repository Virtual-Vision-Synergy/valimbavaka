package org.vvs.valimbavaka.feature.expense.service;

import java.time.LocalDate;
import java.util.Map;
import java.util.UUID;

import org.vvs.valimbavaka.feature.expense.domain.ExpenseFilter;
import org.vvs.valimbavaka.feature.expense.dto.CashOutRDto;
import org.vvs.valimbavaka.feature.expense.dto.ExpenseRDto;
import org.vvs.valimbavaka.feature.expense.dto.ExpenseSummaryRDto;
import org.vvs.valimbavaka.feature.expense.dto.ExpenseWDto;
import org.vvs.valimbavaka.shared.dto.PageQuery;
import org.vvs.valimbavaka.shared.dto.PageResponse;

/** Internal expenses of the shop (DEP-01); {@link #getCashTotals} is the port of the closing (JR-06). */
public interface ExpenseService {

    /** Longest period of a list, a summary or an export, both days included. */
    int MAX_PERIOD_DAYS = 366;

    /** Most recent first by default. 422 if the period is reversed or longer than {@link #MAX_PERIOD_DAYS} days. */
    PageResponse<ExpenseRDto> getExpenses(PageQuery query, ExpenseFilter filter);

    /** Totals of the validated expenses of the period, the withdrawals apart; same checks as the list. */
    ExpenseSummaryRDto getSummary(LocalDate from, LocalDate to);

    /**
     * Records an expense on today's business day and traces it in the journal. 409 if today is not opened or already
     * closed; 422 if the location is not a point of sale with a till, or for a withdrawal that is not in cash or does
     * not say who took it.
     */
    ExpenseRDto recordExpense(ExpenseWDto request);

    /**
     * Cancels an expense, traced in the journal. 404 if it is unknown; 409 if it is already cancelled or if its day
     * is closed: the cash of a closed day is frozen.
     */
    ExpenseRDto cancelExpense(UUID expenseId, String reason);

    /** Cash taken out of each till by the validated expenses and withdrawals of the day; absent without any. */
    Map<UUID, CashOutRDto> getCashTotals(LocalDate day);
}
