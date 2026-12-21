package org.vvs.valimbavaka.feature.report.repository;

import java.math.BigDecimal;
import java.util.UUID;

import org.jspecify.annotations.Nullable;

/**
 * Raw turnover of one product range over a period (RPT-04); ranges that sold nothing have no row. The identifier, code
 * and label are all {@code null} on the row of the articles without a range.
 */
public record RangeRevenue(
        @Nullable UUID rangeId,
        @Nullable String code,
        @Nullable String label,
        @Nullable BigDecimal revenue) {}
