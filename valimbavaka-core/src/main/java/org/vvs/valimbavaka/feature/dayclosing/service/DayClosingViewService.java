package org.vvs.valimbavaka.feature.dayclosing.service;

import java.time.LocalDate;

import org.jspecify.annotations.Nullable;

import org.vvs.valimbavaka.feature.dayclosing.dto.DayClosingViewRDto;

/** Closing shown on the screen (JR-09). */
public interface DayClosingViewService {

    /**
     * Closing of the day of the date, today when {@code null}. A user without the permission to review the gaps does
     * not see what is expected on a line before it is counted, twice if the first count differs. A closed day shows
     * the quantities frozen by the lock, whatever moved since. 409 if the day was not opened.
     */
    DayClosingViewRDto getView(@Nullable LocalDate date);
}
