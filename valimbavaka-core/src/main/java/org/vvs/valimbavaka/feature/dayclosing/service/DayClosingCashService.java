package org.vvs.valimbavaka.feature.dayclosing.service;

import org.vvs.valimbavaka.feature.dayclosing.dto.ClosingCashRDto;
import org.vvs.valimbavaka.feature.dayclosing.dto.ClosingCashWDto;

/** Evening cash of today by location (JR-06): what the sales should have left in the till and what was counted. */
public interface DayClosingCashService {

    /**
     * Cash of today: computed from the sales while the day is open, as frozen by the lock once it is closed. 409 if
     * today's day is not opened.
     */
    ClosingCashRDto getCash();

    /**
     * Saves the counted cash (a new count of a location replaces the previous one, the others stay) and returns the
     * cash of today. All or nothing.
     *
     * @throws org.vvs.valimbavaka.core.exception.NotFoundException 404 if a location is not part of the closing
     * @throws org.vvs.valimbavaka.core.exception.ConflictException 409 if today's day is not open
     * @throws org.vvs.valimbavaka.core.exception.BusinessException 422 if a location is sent twice
     */
    ClosingCashRDto saveCash(ClosingCashWDto request);
}
