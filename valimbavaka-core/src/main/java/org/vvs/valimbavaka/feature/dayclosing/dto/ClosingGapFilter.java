package org.vvs.valimbavaka.feature.dayclosing.dto;

import java.time.LocalDate;

import org.jspecify.annotations.Nullable;

import org.vvs.valimbavaka.feature.dayclosing.domain.ClosingGapStatus;

/** Which gaps to list: every day and every status when absent. */
public record ClosingGapFilter(
        @Nullable LocalDate from,
        @Nullable LocalDate to,
        @Nullable ClosingGapStatus status) {}
