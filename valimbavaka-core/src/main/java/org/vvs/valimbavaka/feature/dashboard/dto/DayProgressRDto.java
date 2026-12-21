package org.vvs.valimbavaka.feature.dashboard.dto;

import java.time.Instant;

import org.jspecify.annotations.Nullable;

import org.vvs.valimbavaka.feature.day.domain.DayStatus;

/**
 * Real state of today's business day (DSH-01): everything is {@code null} while it is not opened; {@code closedAt}
 * stays {@code null} until it is closed. No planned time is ever given.
 */
public record DayProgressRDto(
        @Nullable DayStatus status,
        @Nullable Instant openedAt,
        @Nullable String openedByName,
        @Nullable Instant closedAt) {}
