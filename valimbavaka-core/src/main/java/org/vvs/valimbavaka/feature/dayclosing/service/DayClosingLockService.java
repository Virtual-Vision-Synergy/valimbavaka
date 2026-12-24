package org.vvs.valimbavaka.feature.dayclosing.service;

import java.time.LocalDate;

import org.jspecify.annotations.Nullable;

import org.vvs.valimbavaka.feature.dayclosing.dto.DayClosingViewRDto;

/**
 * Lock of today's closing (JR-06): once the evening count is complete and every gap has its reason, the administrator
 * closes the day. The closing is then frozen on the count lines and nothing more is recorded for that date.
 */
public interface DayClosingLockService {

    /**
     * Rereads the reconciliation of the day of the date, today when {@code null}, checks that every line is counted,
     * that nothing moved since and that every gap is justified, freezes the expected cash of each location, keeps the
     * gaps for the administrator, closes the day and traces the closing in the journal. All or nothing; returns the reconciliation of the closed day.
     *
     * @throws org.vvs.valimbavaka.core.exception.ConflictException 409 if that day is not open (not opened,
     *     already closed, or closed by a simultaneous request)
     * @throws org.vvs.valimbavaka.core.exception.BusinessException 422 if a line is not counted, moved since its count or has a gap without reason,
     *     or a location that expects cash has no counted amount
     */
    DayClosingViewRDto lock(@Nullable LocalDate date);
}
