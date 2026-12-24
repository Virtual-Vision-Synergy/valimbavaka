package org.vvs.valimbavaka.feature.dayclosing.dto;

import java.math.BigDecimal;
import java.util.UUID;

import org.jspecify.annotations.Nullable;

import org.vvs.valimbavaka.feature.dayclosing.domain.ClosingCountStatus;
import org.vvs.valimbavaka.feature.dayclosing.domain.ClosingGapReason;
import org.vvs.valimbavaka.feature.dayclosing.domain.DayClosingCount;

/**
 * Line of the closing as the signed-in user may see it (JR-09): the quantities of {@link ClosingLineRDto}, all
 * {@code null} while the user counts blind, and the saved count with where it stands.
 * {@code seenGap}, for the administrator only, is the gap shown before a new count.
 */
public record ClosingViewLineRDto(
        UUID articleId,
        String reference,
        String name,
        @Nullable BigDecimal opening,
        @Nullable BigDecimal received,
        @Nullable BigDecimal transferred,
        @Nullable BigDecimal returned,
        @Nullable BigDecimal sold,
        @Nullable BigDecimal delivered,
        @Nullable BigDecimal salon,
        @Nullable BigDecimal shooting,
        @Nullable BigDecimal theoretical,
        @Nullable BigDecimal systemStock,
        ClosingCountStatus status,
        @Nullable BigDecimal counted,
        @Nullable ClosingGapReason reason,
        @Nullable String note,
        @Nullable BigDecimal seenGap) {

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
                count.getNote(),
                count.getSeenGap());
    }

    /** For a user who counts blind: the quantities only once the status reveals them, never the gap seen before. */
    public ClosingViewLineRDto blind() {
        var shown = status.revealsExpected();
        return new ClosingViewLineRDto(
                articleId,
                reference,
                name,
                shown ? opening : null,
                shown ? received : null,
                shown ? transferred : null,
                shown ? returned : null,
                shown ? sold : null,
                shown ? delivered : null,
                shown ? salon : null,
                shown ? shooting : null,
                shown ? theoretical : null,
                shown ? systemStock : null,
                status,
                counted,
                reason,
                note,
                null);
    }
}
