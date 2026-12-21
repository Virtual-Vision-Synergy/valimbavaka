package org.vvs.valimbavaka.feature.dayclosing.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import org.vvs.valimbavaka.feature.day.domain.DayStatus;

/**
 * Evening cash of today, one line per location in the order store, delivery, salon (JR-06). The salon services
 * ({@code servicesCount}, {@code servicesTotal}) are given apart: their payment method is not recorded, so they are
 * not part of the expected cash.
 */
public record ClosingCashRDto(
        LocalDate businessDate,
        DayStatus status,
        List<ClosingCashLineRDto> locations,
        int servicesCount,
        BigDecimal servicesTotal) {}
