package org.vvs.valimbavaka.feature.dayclosing.service.impl;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

import org.vvs.valimbavaka.feature.dayclosing.dto.ClosingCashRDto;
import org.vvs.valimbavaka.feature.dayclosing.dto.ClosingStockRowRDto;
import org.vvs.valimbavaka.feature.sale.dto.SaleDaySummaryRDto;

/** Figures of a closed day, read once for its export (JR-06). */
record ClosingExportData(
        LocalDate businessDate,
        Instant closedAt,
        String closedBy,
        ClosingCashRDto cash,
        List<ClosingStockRowRDto> stock,
        SaleDaySummaryRDto sales) {}
