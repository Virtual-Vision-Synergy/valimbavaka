package org.vvs.valimbavaka.feature.dayclosing.dto;

import java.time.LocalDate;

import org.jspecify.annotations.Nullable;

/**
 * Points to check before the lock (JR-06): warnings, except the last one. {@code deliveriesDone} counts the
 * deliveries of that day, late ones included, that are delivered, failed or cancelled, out of {@code deliveriesTotal};
 * {@code lateShootings} the shooting exits still out after their expected return, whatever their day;
 * {@code forgottenDate} the oldest day before today that nobody closed, {@code null} when there is none. Only
 * {@code blockingDate} blocks the lock (JR-15): the older day to close before this one, {@code null} without any.
 */
public record ClosingChecklistRDto(
        long deliveriesDone,
        long deliveriesTotal,
        long lateShootings,
        @Nullable LocalDate forgottenDate,
        @Nullable LocalDate blockingDate) {}
