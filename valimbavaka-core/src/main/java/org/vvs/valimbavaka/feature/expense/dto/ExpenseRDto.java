package org.vvs.valimbavaka.feature.expense.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

import org.jspecify.annotations.Nullable;

import org.vvs.valimbavaka.feature.expense.domain.ExpenseCategory;
import org.vvs.valimbavaka.feature.expense.domain.ExpensePayment;
import org.vvs.valimbavaka.feature.expense.domain.ExpenseStatus;
import org.vvs.valimbavaka.shared.excel.annotation.ExcelColumn;

/**
 * Internal expense (DEP-01). The annotated components are the columns of the xlsx and PDF exports, with French
 * labels, the withdrawals (DEP-02) left out of the total; {@code stockLocationLabel} is empty when the location is no
 * longer active.
 */
public record ExpenseRDto(
        UUID id,

        @ExcelColumn(header = "Date", order = 1, width = 12) LocalDate businessDate,

        @ExcelColumn(header = "Numéro", order = 2, width = 12)
        String number,

        ExpenseCategory category,

        @ExcelColumn(header = "Catégorie", order = 3, width = 24)
        String categoryLabel,

        @ExcelColumn(header = "Motif", order = 4, width = 40)
        String reason,

        @ExcelColumn(header = "Bénéficiaire", order = 5, width = 22) @Nullable
        String beneficiary,

        ExpensePayment paymentMethod,

        @ExcelColumn(header = "Règlement", order = 6, width = 14)
        String paymentLabel,

        UUID stockLocationId,

        @ExcelColumn(header = "Caisse", order = 7, width = 14) @Nullable
        String stockLocationLabel,

        @ExcelColumn(
                header = "Montant (Ar)",
                order = 8,
                format = "#,##0.00",
                width = 16,
                total = "status.name() == 'VALIDATED' and category.name() != 'WITHDRAWAL' ? amount : null")
        BigDecimal amount,

        @ExcelColumn(header = "Saisie par", order = 9, width = 22)
        String recordedByName,

        ExpenseStatus status,

        @ExcelColumn(header = "Statut", order = 10, width = 12)
        String statusLabel,

        @ExcelColumn(header = "Motif d'annulation", order = 11, width = 30) @Nullable
        String cancelReason,

        Instant createdAt) {}
