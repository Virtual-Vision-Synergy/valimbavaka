package org.vvs.valimbavaka.feature.dayoverview.dto;

import java.time.LocalDate;
import java.util.List;

/**
 * Money of a business day by payment method (VTE-13): only the methods used that day.
 *
 * @param cashHidden true when the amounts in cash are left out: the user still has to count the till of that day
 *     without knowing them (JR-09)
 */
public record DayPaymentsRDto(LocalDate businessDate, boolean cashHidden, List<DayPaymentRDto> payments) {}
