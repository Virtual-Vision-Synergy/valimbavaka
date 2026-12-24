package org.vvs.valimbavaka.feature.dayclosing.dto;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import org.vvs.valimbavaka.feature.day.domain.DayStatus;

/** Closing of a day as the signed-in user may see it (JR-09), one block per location. */
public record DayClosingViewRDto(
        UUID businessDayId, LocalDate businessDate, DayStatus status, List<ClosingViewLocationRDto> locations) {}
