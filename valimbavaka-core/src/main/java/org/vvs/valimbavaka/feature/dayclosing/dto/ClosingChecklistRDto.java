package org.vvs.valimbavaka.feature.dayclosing.dto;

import java.time.LocalDate;

import org.jspecify.annotations.Nullable;

/**
 * Points to check before the lock (JR-06): warnings, they never block it. {@code deliveriesDone} counts the
 * deliveries scheduled that day that are delivered, failed or cancelled, out of {@code deliveriesTotal};
 * {@code lateShootings} the shooting exits still out after their expected return, whatever their day; {@code forgottenDate} the oldest
 * day before today that nobody closed, {@code null} when there is none.
 */
public record ClosingChecklistRDto(
        long deliveriesDone,
        long deliveriesTotal,
        long lateShootings,
        @Nullable LocalDate forgottenDate) {}
