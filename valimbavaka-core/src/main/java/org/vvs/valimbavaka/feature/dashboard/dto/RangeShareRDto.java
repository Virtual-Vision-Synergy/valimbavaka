package org.vvs.valimbavaka.feature.dashboard.dto;

import java.math.BigDecimal;
import java.util.UUID;

import org.jspecify.annotations.Nullable;

/**
 * One product range of the revenue split (DSH-04): net turnover of its articles over the day and share of the
 * turnover of all ranges in percent, one decimal. The articles without a range make one entry, without identifier nor
 * code.
 */
public record RangeShareRDto(
        @Nullable UUID rangeId, @Nullable String code, String label, BigDecimal revenue, BigDecimal sharePercent) {}
