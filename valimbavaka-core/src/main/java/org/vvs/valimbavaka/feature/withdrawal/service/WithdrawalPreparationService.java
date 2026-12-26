package org.vvs.valimbavaka.feature.withdrawal.service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Map;
import java.util.UUID;

import org.vvs.valimbavaka.feature.withdrawal.dto.WithdrawalConfirmationWDto;
import org.vvs.valimbavaka.feature.withdrawal.dto.WithdrawalCorrectionWDto;
import org.vvs.valimbavaka.feature.withdrawal.dto.WithdrawalPreparationRDto;
import org.vvs.valimbavaka.feature.withdrawal.dto.WithdrawalRDto;

/**
 * Withdrawals prepared by a closing (DEP-04): the cash leaves the till with the closing, the administrator then says
 * how much was received. The closing (JR-06) checks the count and holds the day before it calls {@link #prepare}.
 */
public interface WithdrawalPreparationService {

    /** Prepares the cash of a till for the owner, traced in the journal; 409 if that till already has one that day. */
    void prepare(LocalDate businessDate, UUID stockLocationId, BigDecimal amount);

    /**
     * The prepared cash was received, traced in the journal; another amount is a gap to review (JR-09). 404 if it is
     * unknown, 409 if it is already done or cancelled.
     */
    WithdrawalRDto confirm(UUID withdrawalId, WithdrawalConfirmationWDto request);

    /**
     * The amount received was typed wrong (DEP-05): traced in the journal with both amounts and the motive, the gap to
     * review follows. 404 if it is unknown, 409 if it was not prepared then confirmed, 422 for the same amount.
     */
    WithdrawalRDto correct(UUID withdrawalId, WithdrawalCorrectionWDto request);

    /** Prepared withdrawals that left the tills of the day, by location, done since or not. */
    Map<UUID, WithdrawalPreparationRDto> getPreparations(LocalDate day);

    /** Prepared cash put back in each till that day, cancelled after the lock of its own day. */
    Map<UUID, BigDecimal> getReturnedTotals(LocalDate day);
}
