package org.vvs.valimbavaka.feature.withdrawal.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

import org.junit.jupiter.api.Test;

import org.vvs.valimbavaka.core.exception.ConflictException;

class WithdrawalTest {

    private static final Instant NOW = Instant.parse("2026-12-23T09:00:00Z");

    private final Withdrawal sut = Withdrawal.record(
            "DEC-0001",
            new WithdrawalDraft(
                    LocalDate.of(2026, 12, 23),
                    UUID.randomUUID(),
                    "Hanta Rasolofoson",
                    new WithdrawalDraft.Content(new BigDecimal("300000"), "Le chef", null)));

    @Test
    void record_newWithdrawal_isValidated() {
        assertThat(sut.getStatus()).isEqualTo(WithdrawalStatus.VALIDATED);
        assertThat(sut.getCancelReason()).isNull();
        assertThat(sut.getCancelledAt()).isNull();
    }

    @Test
    void cancel_validatedWithdrawal_keepsTheReasonAndTheTime() {
        // Act
        sut.cancel("saisie deux fois", NOW);

        // Assert
        assertThat(sut.getStatus()).isEqualTo(WithdrawalStatus.CANCELLED);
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
