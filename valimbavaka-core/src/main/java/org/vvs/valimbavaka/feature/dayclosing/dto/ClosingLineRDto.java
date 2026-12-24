package org.vvs.valimbavaka.feature.dayclosing.dto;

import java.math.BigDecimal;
import java.util.UUID;

import org.jspecify.annotations.Nullable;

import org.vvs.valimbavaka.feature.dayclosing.domain.ClosingGapReason;

/**
 * Reconciliation of one article in one location for the day (JR-04). {@code opening} is the quantity held when the
 * day started; {@code received} is the stock entered directly in the location during the day (supplier receipts,
 * productions, inventory corrections: negative when an inventory lowered the stock); the six other components are the
 * day's movements, each as a positive quantity; {@code theoretical} is
 * {@code opening + received + transferred + returned - sold - delivered - salon - shooting}. {@code systemStock} is
 * what the stock ledger holds now (the starting point of the evening count) and {@code gap} is
 * {@code systemStock - theoretical}: zero, since every type of movement has its component. {@code counted} and {@code reason} are the evening count saved by the
 * administrator (JR-05), null until the line is counted; the reason is only present when the count differs from
 * {@code theoretical}. {@code countedGap} is the gap measured when the line was counted: a sale made since does not
 * change it (JR-13).
 */
public record ClosingLineRDto(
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
        BigDecimal gap,
        @Nullable BigDecimal counted,
        @Nullable BigDecimal countedGap,
        @Nullable ClosingGapReason reason) {}
