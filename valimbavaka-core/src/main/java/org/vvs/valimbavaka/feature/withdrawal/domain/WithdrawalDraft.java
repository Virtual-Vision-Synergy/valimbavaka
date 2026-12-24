package org.vvs.valimbavaka.feature.withdrawal.domain;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

import org.jspecify.annotations.Nullable;

/**
 * Checked content of a new withdrawal (DEP-02), ready to be saved.
 *
 * @param businessDate open day the withdrawal belongs to
 * @param stockLocationId point of sale whose till gives the cash
 * @param recordedByName full name of the account recording it, copied for display
 */
public record WithdrawalDraft(LocalDate businessDate, UUID stockLocationId, String recordedByName, Content content) {

    /** What the user typed, trimmed. */
    public record Content(
            BigDecimal amount, String beneficiary, @Nullable String reason) {}
}
