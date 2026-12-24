package org.vvs.valimbavaka.feature.day.dto;

import java.time.LocalDate;

import org.jspecify.annotations.Nullable;

import org.vvs.valimbavaka.feature.day.domain.DayStatus;

/**
 * Where today stands, without the dispatch grid (SRV-06: read by the notification bell every few minutes).
 *
 * @param status {@code null} when today is not opened yet
 * @param previousDay last day opened before today, {@code null} for the very first one
 */
public record DayStatusRDto(
        LocalDate businessDate,
        @Nullable DayStatus status,
        @Nullable LocalDate previousDay,
        @Nullable DayStatus previousDayStatus) {}
