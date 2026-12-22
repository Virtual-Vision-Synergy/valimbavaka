package org.vvs.valimbavaka.feature.dayclosing.service;

import java.time.LocalDate;

import org.jspecify.annotations.Nullable;

/**
 * Closing of a day as a file to print or keep (JR-06): cash and stock as frozen by the lock, so that a later stock
 * movement does not change them, and the articles sold. Only a closed day is exported.
 */
public interface DayClosingExportService {

    /**
     * One sheet per block: information, cash, stock, articles sold.
     *
     * @param date the day, today in Madagascar time when {@code null}
     * @throws org.vvs.valimbavaka.core.exception.ConflictException 409 if that day is not closed
     */
    ClosingFile exportXlsx(@Nullable LocalDate date);

    /** The same figures as {@link #exportXlsx} on paper, with a place to sign. */
    ClosingFile exportPdf(@Nullable LocalDate date);
}
