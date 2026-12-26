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

    private static final WithdrawalDraft DRAFT = new WithdrawalDraft(
            LocalDate.of(2026, 12, 23),
            UUID.randomUUID(),
            "Hanta Rasolofoson",
            new WithdrawalDraft.Content(new BigDecimal("300000"), "Le chef", null));

    private final Withdrawal sut = Withdrawal.record("DEC-0001", DRAFT);

    @Test
    void record_newWithdrawal_isValidated() {
        assertThat(sut.getStatus()).isEqualTo(WithdrawalStatus.VALIDATED);
        assertThat(sut.getReceivedAmount()).isEqualByComparingTo("300000");
        assertThat(sut.getPreparedAt()).isNull();
        assertThat(sut.getCancelReason()).isNull();
        assertThat(sut.getCancelledAt()).isNull();
    }

    @Test
    void cancel_validatedWithdrawal_keepsTheReasonAndTheTime() {
        // Act
        sut.cancel("saisie deux fois", NOW, null);

        // Assert
        assertThat(sut.getStatus()).isEqualTo(WithdrawalStatus.CANCELLED);
        assertThat(sut.getCancelReason()).isEqualTo("saisie deux fois");
        assertThat(sut.getCancelledAt()).isEqualTo(NOW);
    }

    @Test
    void cancel_twice_throwsConflictExceptionAndKeepsTheFirstReason() {
        // Arrange
        sut.cancel("saisie deux fois", NOW, null);

        // Act + Assert
        assertThatThrownBy(() -> sut.cancel("autre", NOW, null)).isInstanceOf(ConflictException.class);
        assertThat(sut.getCancelReason()).isEqualTo("saisie deux fois");
    }

    @Test
    void confirm_preparedWithdrawal_keepsBothAmounts() {
        // Arrange
        var prepared = Withdrawal.prepare("DEC-0002", DRAFT, NOW);
        assertThat(prepared.getStatus()).isEqualTo(WithdrawalStatus.PREPARED);
        assertThat(prepared.getReceivedAmount()).isNull();

        // Act
        prepared.confirm(new WithdrawalReceipt(new BigDecimal("290000"), "Miora", "Miora Rakoto", NOW));

        // Assert
        assertThat(prepared.getStatus()).isEqualTo(WithdrawalStatus.VALIDATED);
        assertThat(prepared.getAmount()).isEqualByComparingTo("300000");
        assertThat(prepared.getReceivedAmount()).isEqualByComparingTo("290000");
        assertThat(prepared.getBeneficiary()).isEqualTo("Miora");
        assertThat(prepared.getConfirmedByName()).isEqualTo("Miora Rakoto");
    }

    @Test
    void confirm_alreadyDoneOrCancelled_throwsConflictException() {
        // Arrange
        var receipt = new WithdrawalReceipt(BigDecimal.ONE, "Miora", "Miora Rakoto", NOW);
        var cancelled = Withdrawal.prepare("DEC-0002", DRAFT, NOW);
        cancelled.cancel("reste en caisse", NOW, LocalDate.of(2026, 12, 24));

        // Act + Assert
        assertThatThrownBy(() -> sut.confirm(receipt))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("déjà effectué");
        assertThatThrownBy(() -> cancelled.confirm(receipt))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("déjà annulé");
        assertThat(cancelled.getReturnedOn()).isEqualTo(LocalDate.of(2026, 12, 24));
    }

    @Test
    void correctReceived_confirmedPreparation_changesOnlyTheAmountReceived() {
        // Arrange
        var prepared = Withdrawal.prepare("DEC-0002", DRAFT, NOW);
        prepared.confirm(new WithdrawalReceipt(new BigDecimal("29000"), "Miora", "Miora Rakoto", NOW));

        // Act
        prepared.correctReceived(new BigDecimal("290000"));

        // Assert
        assertThat(prepared.getReceivedAmount()).isEqualByComparingTo("290000");
        assertThat(prepared.getAmount()).isEqualByComparingTo("300000");
        assertThat(prepared.getStatus()).isEqualTo(WithdrawalStatus.VALIDATED);
        assertThat(prepared.getConfirmedAt()).isEqualTo(NOW);
    }

    @Test
    void correctReceived_directPreparedOrCancelled_throwsConflictException() {
        // Arrange
        var prepared = Withdrawal.prepare("DEC-0002", DRAFT, NOW);
        var cancelled = Withdrawal.record("DEC-0003", DRAFT);
        cancelled.cancel("saisie deux fois", NOW, null);

        // Act + Assert
        assertThatThrownBy(() -> sut.correctReceived(BigDecimal.ONE))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("saisi directement");
        assertThatThrownBy(() -> prepared.correctReceived(BigDecimal.ONE))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("pas encore confirmé");
        assertThatThrownBy(() -> cancelled.correctReceived(BigDecimal.ONE))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("annulé");
        assertThat(sut.getReceivedAmount()).isEqualByComparingTo("300000");
    }
}
