package org.vvs.valimbavaka.feature.dayclosing.dto;

/**
 * Points to check before the lock (JR-06): warnings, they never block it. {@code deliveriesDone} counts the
 * deliveries scheduled today that are delivered, failed or cancelled, out of {@code deliveriesTotal};
 * {@code lateShootings} the shooting exits still out after their expected return, whatever their day.
 */
public record ClosingChecklistRDto(long deliveriesDone, long deliveriesTotal, long lateShootings) {}
