package org.vvs.valimbavaka.feature.dayoverview.dto;

import java.time.LocalDate;
import java.util.List;

/** Money of a business day by payment method (VTE-13): only the methods used that day. */
public record DayPaymentsRDto(LocalDate businessDate, List<DayPaymentRDto> payments) {}
