package org.vvs.valimbavaka.feature.dayclosing.dto;

import java.math.BigDecimal;
import java.util.UUID;

import org.jspecify.annotations.Nullable;

import org.vvs.valimbavaka.feature.dayclosing.domain.ClosingCountStatus;
import org.vvs.valimbavaka.feature.dayclosing.domain.ClosingGapReason;
import org.vvs.valimbavaka.feature.dayclosing.domain.DayClosingCount;

/**
 * Line of the closing: the quantities of {@link ClosingLineRDto}, and the saved count with where it stands.
 */
public record ClosingViewLineRDto(
        UUID articleId,
        String reference,
        String name,
        BigDecimal opening,
        BigDecimal received,
        BigDecimal transferred,
        BigDecimal returned,
        BigDecimal sold,
        BigDecimal delivered,
        BigDecimal salon,
        BigDecimal shooting,
        BigDecimal theoretical,
        BigDecimal systemStock,
        ClosingCountStatus status,
        @Nullable BigDecimal counted,
        @Nullable ClosingGapReason reason,
        @Nullable String note) {

    /** Before any count. */
    public static ClosingViewLineRDto of(ClosingLineRDto line) {
        return new ClosingViewLineRDto(
                line.articleId(),
                line.reference(),
                line.name(),
                line.opening(),
                line.received(),
                line.transferred(),
                line.returned(),
                line.sold(),
                line.delivered(),
                line.salon(),
                line.shooting(),
                line.theoretical(),
                line.systemStock(),
                ClosingCountStatus.NOT_COUNTED,
                null,
                null,
                null);
    }

    /** With its count, against the given theoretical quantity: the current one, or the frozen one of a closed day. */
    public ClosingViewLineRDto counted(DayClosingCount count, BigDecimal expected) {
        return new ClosingViewLineRDto(
                articleId,
                reference,
                name,
                opening,
                received,
                transferred,
                returned,
                sold,
                delivered,
                salon,
                shooting,
                expected,
                systemStock,
                count.status(expected),
                count.getCountedQuantity(),
                count.getReason(),
                count.getNote());
    }
}
