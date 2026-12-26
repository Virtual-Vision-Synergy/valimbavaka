package org.vvs.valimbavaka.feature.withdrawal.service.impl;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.vvs.valimbavaka.core.exception.BusinessException;
import org.vvs.valimbavaka.core.exception.ConflictException;
import org.vvs.valimbavaka.core.exception.NotFoundException;
import org.vvs.valimbavaka.feature.journal.domain.JournalAction;
import org.vvs.valimbavaka.feature.journal.service.JournalService;
import org.vvs.valimbavaka.feature.withdrawal.domain.Withdrawal;
import org.vvs.valimbavaka.feature.withdrawal.domain.WithdrawalDraft;
import org.vvs.valimbavaka.feature.withdrawal.domain.WithdrawalReceipt;
import org.vvs.valimbavaka.feature.withdrawal.domain.WithdrawalStatus;
import org.vvs.valimbavaka.feature.withdrawal.dto.WithdrawalConfirmationWDto;
import org.vvs.valimbavaka.feature.withdrawal.dto.WithdrawalCorrectionWDto;
import org.vvs.valimbavaka.feature.withdrawal.mapper.WithdrawalMapperImpl;
import org.vvs.valimbavaka.feature.withdrawal.repository.WithdrawalRepository;
import org.vvs.valimbavaka.feature.withdrawal.service.HandOverGapRecorder;
import org.vvs.valimbavaka.feature.withdrawal.service.HandOverGapRecorder.HandOverGap;

/** DEP-04: cash prepared by the closing, then confirmed by the administrator. */
@ExtendWith(MockitoExtension.class)
class WithdrawalPreparationServiceImplTest {

    private static final LocalDate DAY = LocalDate.of(2026, 12, 26);
    private static final Instant NOW = Instant.parse("2026-12-26T16:00:00Z");
    private static final UUID STORE = UUID.randomUUID();
    private static final UUID WITHDRAWAL_ID = UUID.randomUUID();
    private static final WithdrawalDraft DRAFT = new WithdrawalDraft(
            DAY, STORE, "Hanta R.", new WithdrawalDraft.Content(new BigDecimal("929420"), "Le chef", null));

    @Mock
    private WithdrawalRepository withdrawalRepository;

    @Mock
    private WithdrawalPolicy policy;

    @Mock
    private HandOverGapRecorder gapRecorder;

    @Mock
    private JournalService journalService;

    private WithdrawalPreparationServiceImpl sut;

    @BeforeEach
    void setUp() {
        lenient().when(policy.authorName()).thenReturn("Miora A.");
        sut = new WithdrawalPreparationServiceImpl(
                withdrawalRepository,
                new WithdrawalMapperImpl(),
                policy,
                gapRecorder,
                journalService,
                Clock.fixed(NOW, ZoneOffset.UTC));
    }

    @Test
    void prepare_tillWithoutPreparation_savesItAndTracesIt() {
        // Arrange
        when(policy.draft(any(), eq(DAY))).thenReturn(DRAFT);
        when(withdrawalRepository.nextNumber()).thenReturn(5L);
        when(withdrawalRepository.save(any())).thenAnswer(call -> call.getArgument(0));

        // Act
        sut.prepare(DAY, STORE, new BigDecimal("929420"));

        // Assert
        var saved = ArgumentCaptor.forClass(Withdrawal.class);
        verify(withdrawalRepository).save(saved.capture());
        assertThat(saved.getValue().getStatus()).isEqualTo(WithdrawalStatus.PREPARED);
        assertThat(saved.getValue().getPreparedAt()).isEqualTo(NOW);
        verify(journalService).record(eq(JournalAction.CREATE), any(), any(), contains("DEC-0005 préparé"));
    }

    @Test
    void prepare_tillAlreadyPrepared_throwsConflictExceptionAndSavesNothing() {
        // Arrange
        when(withdrawalRepository.preparedOn(DAY)).thenReturn(List.of(prepared()));

        // Act + Assert
        assertThatThrownBy(() -> sut.prepare(DAY, STORE, BigDecimal.TEN)).isInstanceOf(ConflictException.class);
        verify(withdrawalRepository, never()).save(any());
        verifyNoInteractions(journalService);
    }

    @Test
    void confirm_wholeAmount_isDoneWithoutGap() {
        // Arrange
        stub(prepared());

        // Act
        var done = sut.confirm(WITHDRAWAL_ID, received("929420.00"));

        // Assert
        assertThat(done.status()).isEqualTo(WithdrawalStatus.VALIDATED);
        assertThat(done.receivedAmount()).isEqualByComparingTo("929420");
        assertThat(done.confirmedByName()).isEqualTo("Miora A.");
        verifyNoInteractions(gapRecorder);
    }

    @Test
    void confirm_anotherAmount_recordsTheGapOfTheDayOfTheCash() {
        // Arrange
        stub(prepared());

        // Act
        sut.confirm(WITHDRAWAL_ID, received("900000"));

        // Assert
        var gap = ArgumentCaptor.forClass(HandOverGap.class);
        verify(gapRecorder).record(gap.capture());
        assertThat(gap.getValue().businessDate()).isEqualTo(DAY);
        assertThat(gap.getValue().prepared()).isEqualByComparingTo("929420");
        assertThat(gap.getValue().received()).isEqualByComparingTo("900000");
    }

    @Test
    void confirm_alreadyDone_throwsConflictExceptionWithoutGap() {
        // Arrange
        stub(Withdrawal.record("DEC-0001", DRAFT));

        // Act + Assert
        assertThatThrownBy(() -> sut.confirm(WITHDRAWAL_ID, received("1"))).isInstanceOf(ConflictException.class);
        verifyNoInteractions(gapRecorder, journalService);
    }

    @Test
    void confirm_unknown_throwsNotFoundException() {
        when(withdrawalRepository.findByIdForUpdate(WITHDRAWAL_ID)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> sut.confirm(WITHDRAWAL_ID, received("1"))).isInstanceOf(NotFoundException.class);
    }

    @Test
    void correct_anotherAmount_tracesBothAmountsAndMovesTheGap() {
        // Arrange
        stub(confirmed("92942"));

        // Act
        var done = sut.correct(WITHDRAWAL_ID, correction("929420"));

        // Assert
        assertThat(done.receivedAmount()).isEqualByComparingTo("929420");
        var gap = ArgumentCaptor.forClass(HandOverGap.class);
        verify(gapRecorder).correct(gap.capture(), eq("zéro oublié"));
        assertThat(gap.getValue().received()).isEqualByComparingTo("929420");
        var text = ArgumentCaptor.forClass(String.class);
        verify(journalService).record(eq(JournalAction.UPDATE), any(), any(), text.capture());
        assertThat(text.getValue().replaceAll("\\h", " "))
                .isEqualTo("Décaissement DEC-0005 corrigé : 929 420 Ar reçus au lieu de 92 942 Ar (zéro oublié)");
    }

    @Test
    void correct_sameAmount_throwsBusinessExceptionWithoutTrace() {
        // Arrange
        stub(confirmed("900000"));

        // Act + Assert
        assertThatThrownBy(() -> sut.correct(WITHDRAWAL_ID, correction("900000.00")))
                .isInstanceOf(BusinessException.class)
                .isNotInstanceOf(ConflictException.class);
        verifyNoInteractions(gapRecorder, journalService);
    }

    @Test
    void correct_notConfirmedYet_throwsConflictExceptionWithoutTrace() {
        // Arrange
        stub(prepared());

        // Act + Assert
        assertThatThrownBy(() -> sut.correct(WITHDRAWAL_ID, correction("1"))).isInstanceOf(ConflictException.class);
        verifyNoInteractions(gapRecorder, journalService);
    }

    @Test
    void correct_unknown_throwsNotFoundException() {
        when(withdrawalRepository.findByIdForUpdate(WITHDRAWAL_ID)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> sut.correct(WITHDRAWAL_ID, correction("1"))).isInstanceOf(NotFoundException.class);
    }

    private static Withdrawal confirmed(String received) {
        var withdrawal = prepared();
        withdrawal.confirm(new WithdrawalReceipt(new BigDecimal(received), "Le chef", "Miora A.", NOW));
        return withdrawal;
    }

    private static WithdrawalCorrectionWDto correction(String amount) {
        return new WithdrawalCorrectionWDto(new BigDecimal(amount), " zéro oublié ");
    }

    private void stub(Withdrawal withdrawal) {
        when(withdrawalRepository.findByIdForUpdate(WITHDRAWAL_ID)).thenReturn(Optional.of(withdrawal));
    }

    private static Withdrawal prepared() {
        return Withdrawal.prepare("DEC-0005", DRAFT, NOW);
    }

    private static WithdrawalConfirmationWDto received(String amount) {
        return new WithdrawalConfirmationWDto(new BigDecimal(amount), " Le chef ");
    }
}
