package org.vvs.valimbavaka.feature.dayclosing.service;

import org.vvs.valimbavaka.feature.dayclosing.dto.ClosingChecklistRDto;

/** Points to check before locking today (JR-06): read only, never a condition of the lock. */
public interface DayClosingChecklistService {

    /** Deliveries of today in Madagascar time and late shooting exits; does not need the day to be opened. */
    ClosingChecklistRDto getChecklist();
}
