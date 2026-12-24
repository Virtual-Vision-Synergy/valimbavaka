package org.vvs.valimbavaka.feature.withdrawal.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

import org.jspecify.annotations.Nullable;

import org.vvs.valimbavaka.feature.withdrawal.domain.WithdrawalStatus;
import org.vvs.valimbavaka.shared.excel.annotation.ExcelColumn;

/**
 * Cash handed to someone (DEP-02). The annotated components are the columns of the xlsx and PDF exports, with French
 * labels; {@code stockLocationLabel} is empty when the location is no longer active.
 */
public record WithdrawalRDto(
        UUID id,

        @ExcelColumn(header = "Date", order = 1, width = 12) LocalDate businessDate,

        @ExcelColumn(header = "Numéro", order = 2, width = 12)
        String number,

        @ExcelColumn(header = "Remis à", order = 3, width = 24)
        String beneficiary,

        @ExcelColumn(header = "Motif", order = 4, width = 40) @Nullable
        String reason,

        UUID stockLocationId,

        @ExcelColumn(header = "Caisse", order = 5, width = 14) @Nullable
        String stockLocationLabel,

        @ExcelColumn(
                header = "Montant (Ar)",
                order = 6,
                format = "#,##0.00",
                width = 16,
                total = "status.name() == 'VALIDATED' ? amount : null")
        BigDecimal amount,

        @ExcelColumn(header = "Saisi par", order = 7, width = 22)
        String recordedByName,

        WithdrawalStatus status,

        @ExcelColumn(header = "Statut", order = 8, width = 12)
        String statusLabel,

        @ExcelColumn(header = "Motif d'annulation", order = 9, width = 30) @Nullable
        String cancelReason,

        Instant createdAt) {}
