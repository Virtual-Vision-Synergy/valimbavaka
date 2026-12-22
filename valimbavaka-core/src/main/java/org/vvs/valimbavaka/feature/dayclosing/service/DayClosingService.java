package org.vvs.valimbavaka.feature.dayclosing.service;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import org.jspecify.annotations.Nullable;

import org.vvs.valimbavaka.feature.dayclosing.dto.ClosingGapRDto;
import org.vvs.valimbavaka.feature.dayclosing.dto.DayClosingRDto;

/**
 * Closing reconciliation of today for the administrator (JR-04): for each location and article, what was
 * transferred, returned, sold, delivered, consumed by the salon and taken for a shooting, and the theoretical
 * quantity left. Read only; the counts, the reasons and the lock come with JR-05 and JR-06.
 */
public interface DayClosingService {

    /**
     * Reconciliation of the day of the date, today in Madagascar time (Indian/Antananarivo) when {@code null}. 409 if
     * that day was not opened; a closed day can still be read.
     */
    DayClosingRDto getClosing(@Nullable LocalDate date);

    /**
     * Gaps other than zero of the saved counts of a day. Unlike {@link #getClosing()}, a stock movement recorded after
     * the lock (transfer, inventory) does not change them.
     */
    List<ClosingGapRDto> getFrozenGaps(UUID businessDayId);
}
