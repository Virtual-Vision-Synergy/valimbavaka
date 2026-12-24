package org.vvs.valimbavaka.feature.dayclosing.service;

import java.time.LocalDate;

import org.jspecify.annotations.Nullable;

import org.vvs.valimbavaka.feature.dayclosing.dto.DayClosingCountsWDto;
import org.vvs.valimbavaka.feature.dayclosing.dto.DayClosingViewRDto;

/**
 * Evening count of a closing (JR-05): the administrator or a seller records the counted quantity of each article, in
 * one or several times. A seller counts without seeing what is expected; a gap shows after a second count and is then
 * explained (JR-09).
 */
public interface DayClosingCountService {

    /**
     * Saves the counts of the day of the date, today when {@code null} (a new count of a line replaces the previous
     * one), and returns the closing with them. All or nothing: the theoretical quantity of each line is frozen
     * when saved.
     *
     * @throws org.vvs.valimbavaka.core.exception.NotFoundException 404 if a line is not part of the closing
     * @throws org.vvs.valimbavaka.core.exception.ConflictException 409 if that day is not open (not opened or
     *     already closed)
     * @throws org.vvs.valimbavaka.core.exception.BusinessException 422 if a line is sent twice, a piece is cut, or a
     *     seller gives a reason without note, or the reason kept for the administrator
     */
    DayClosingViewRDto saveCounts(@Nullable LocalDate date, DayClosingCountsWDto request);
}
