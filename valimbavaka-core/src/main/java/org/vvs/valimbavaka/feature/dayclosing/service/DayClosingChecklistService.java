package org.vvs.valimbavaka.feature.dayclosing.service;

import java.time.LocalDate;

import org.jspecify.annotations.Nullable;

import org.vvs.valimbavaka.feature.dayclosing.dto.ClosingChecklistRDto;

/** Points to check before locking today (JR-06): read only, never a condition of the lock. */
public interface DayClosingChecklistService {

    /**
     * Deliveries of the date (today in Madagascar time when {@code null}), late shooting exits and the oldest day
     * nobody closed; does not need the day to be opened.
     */
    ClosingChecklistRDto getChecklist(@Nullable LocalDate date);
}
