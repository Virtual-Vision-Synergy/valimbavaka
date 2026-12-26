package org.vvs.valimbavaka.feature.dayclosing.service;

import java.time.LocalDate;
import java.util.UUID;

import org.jspecify.annotations.Nullable;

import org.vvs.valimbavaka.feature.dayclosing.dto.ClosingCashRDto;
import org.vvs.valimbavaka.feature.dayclosing.dto.ClosingPreparationWDto;

/** Withdrawal prepared by the closing (DEP-04): part of the counted cash is put aside for the owner. */
public interface DayClosingPreparationService {

    /**
     * Saves the count, then prepares the withdrawal of its till, all or nothing. Returns the cash of the day (today when
     * {@code date} is {@code null}).
     *
     * @throws org.vvs.valimbavaka.core.exception.ConflictException 409 if the day is not open or the till already has a
     *     prepared withdrawal
     * @throws org.vvs.valimbavaka.core.exception.BusinessException 422 if the amount is above the counted cash
     */
    ClosingCashRDto prepare(@Nullable LocalDate date, ClosingPreparationWDto request);

    /**
     * Puts the prepared cash back in its till before the lock: the count does not change. 404 without preparation, 409
     * if the day is closed or the cash already received.
     */
    ClosingCashRDto cancel(@Nullable LocalDate date, UUID locationId);
}
