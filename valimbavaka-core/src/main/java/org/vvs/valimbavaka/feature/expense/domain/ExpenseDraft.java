package org.vvs.valimbavaka.feature.expense.domain;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

import org.jspecify.annotations.Nullable;

/**
 * Checked content of a new expense (DEP-01), ready to be saved.
 *
 * @param businessDate open day the expense belongs to
 * @param stockLocationId point of sale whose till pays
 * @param recordedByName full name of the account recording it, copied for display
 */
public record ExpenseDraft(LocalDate businessDate, UUID stockLocationId, String recordedByName, Content content) {

    /** What the user typed, trimmed. */
    public record Content(
            BigDecimal amount,
            ExpenseCategory category,
            ExpensePayment paymentMethod,
            String reason,
            @Nullable String beneficiary) {}
}
