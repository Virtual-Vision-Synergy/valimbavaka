package org.vvs.valimbavaka.feature.expense.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

import org.junit.jupiter.api.Test;

import org.vvs.valimbavaka.core.exception.ConflictException;

class ExpenseTest {

    private static final Instant NOW = Instant.parse("2026-12-23T09:00:00Z");

    private final Expense sut = Expense.record(
            "DEP-0001",
            new ExpenseDraft(
                    LocalDate.of(2026, 12, 23),
                    UUID.randomUUID(),
                    "Hanta Rasolofoson",
                    new ExpenseDraft.Content(
                            new BigDecimal("15000"),
                            ExpenseCategory.MEAL,
                            ExpensePayment.CASH,
                            "déjeuner de l'équipe",
                            null)));

    @Test
    void record_newExpense_isValidated() {
        assertThat(sut.getStatus()).isEqualTo(ExpenseStatus.VALIDATED);
        assertThat(sut.getCancelReason()).isNull();
        assertThat(sut.getCancelledAt()).isNull();
    }

    @Test
    void cancel_validatedExpense_keepsTheReasonAndTheTime() {
        // Act
        sut.cancel("saisie deux fois", NOW);

        // Assert
        assertThat(sut.getStatus()).isEqualTo(ExpenseStatus.CANCELLED);
        assertThat(sut.getCancelReason()).isEqualTo("saisie deux fois");
        assertThat(sut.getCancelledAt()).isEqualTo(NOW);
    }

    @Test
    void cancel_twice_throwsConflictExceptionAndKeepsTheFirstReason() {
        // Arrange
        sut.cancel("saisie deux fois", NOW);

        // Act + Assert
        assertThatThrownBy(() -> sut.cancel("autre", NOW)).isInstanceOf(ConflictException.class);
        assertThat(sut.getCancelReason()).isEqualTo("saisie deux fois");
    }
}
