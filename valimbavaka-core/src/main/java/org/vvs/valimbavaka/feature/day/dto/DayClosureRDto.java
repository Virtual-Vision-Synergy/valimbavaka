package org.vvs.valimbavaka.feature.day.dto;

import java.time.Instant;
import java.util.UUID;

import org.jspecify.annotations.Nullable;

/** Lock of a business day (JR-06): when and by whom. */
public record DayClosureRDto(Instant closedAt, @Nullable UUID closedBy) {}
