package org.vvs.valimbavaka.feature.withdrawal.service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Map;
import java.util.UUID;

import org.jspecify.annotations.Nullable;

import org.vvs.valimbavaka.feature.withdrawal.domain.WithdrawalFilter;
import org.vvs.valimbavaka.feature.withdrawal.dto.WithdrawalRDto;
import org.vvs.valimbavaka.feature.withdrawal.dto.WithdrawalSummaryRDto;
import org.vvs.valimbavaka.feature.withdrawal.dto.WithdrawalWDto;
import org.vvs.valimbavaka.shared.dto.PageQuery;
import org.vvs.valimbavaka.shared.dto.PageResponse;

/** Cash handed to someone out of a till (DEP-02); {@link #getCashTotals} is the port of the closing (JR-06). */
public interface WithdrawalService {

    /** Longest period of a list, a summary or an export, both days included. */
    int MAX_PERIOD_DAYS = 366;

    /** Most recent first by default. 422 if the period is reversed or longer than {@link #MAX_PERIOD_DAYS} days. */
    PageResponse<WithdrawalRDto> getWithdrawals(PageQuery query, WithdrawalFilter filter);

    /** Count and total of the validated withdrawals of the period; same checks as the list. */
    WithdrawalSummaryRDto getSummary(LocalDate from, LocalDate to);

    /**
     * Records a withdrawal on today's business day and traces it in the journal. 409 if today is not opened or
     * already closed; 422 if the location is not a point of sale with a till.
     *
     * <p>A request already recorded under the same key returns its withdrawal as it is now, whatever the day (like a
     * sale, VTE-12).
     *
     * @param requestKey {@code Idempotency-Key} of the request, {@code null} without one
     */
    WithdrawalRDto recordWithdrawal(WithdrawalWDto request, @Nullable UUID requestKey);

    /**
     * Cancels a withdrawal, traced in the journal. 404 if it is unknown; 409 if it is already cancelled or if its day
     * is closed: the cash of a closed day is frozen. One still prepared (DEP-04) is cancelled after the lock too: its
     * cash goes back to the till of today, 409 if today is not open.
     */
    WithdrawalRDto cancelWithdrawal(UUID withdrawalId, String reason);

    /**
     * Cash taken out of each till during the day; a location without one is absent. The cash prepared by the closing
     * (DEP-04) is not in it: {@link WithdrawalPreparationService#getPreparations}.
     */
    Map<UUID, BigDecimal> getCashTotals(LocalDate day);
}
