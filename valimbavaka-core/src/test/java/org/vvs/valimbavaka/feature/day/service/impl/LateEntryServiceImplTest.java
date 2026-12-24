package org.vvs.valimbavaka.feature.day.service.impl;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.time.LocalDate;
import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.vvs.valimbavaka.core.exception.ConflictException;
import org.vvs.valimbavaka.feature.day.domain.BusinessDay;
import org.vvs.valimbavaka.feature.day.exception.LateEntryException;
import org.vvs.valimbavaka.feature.day.repository.BusinessDayRepository;
import org.vvs.valimbavaka.feature.journal.domain.JournalAction;
import org.vvs.valimbavaka.feature.journal.service.JournalService;

/** SYS-17 : saisies gardées sur un poste et envoyées après coup. */
@ExtendWith(MockitoExtension.class)
class LateEntryServiceImplTest {

    private static final LocalDate TODAY = LocalDate.of(2026, 12, 24);
    /** 18:42 le 23/12 à Antananarivo. */
    private static final Instant YESTERDAY_EVENING = Instant.parse("2026-12-23T15:42:00Z");
    /** 00:30 le 24/12 à Antananarivo, encore le 23/12 en UTC. */
    private static final Instant JUST_AFTER_MIDNIGHT = Instant.parse("2026-12-23T21:30:00Z");

    @Mock
    private BusinessDayRepository dayRepository;

    @Mock
    private DayOpeningPolicy policy;

    @Mock
    private JournalService journalService;

    private LateEntryServiceImpl sut;

    @BeforeEach
    void setUp() {
        when(policy.today()).thenReturn(TODAY);
        lenient().when(dayRepository.findByBusinessDate(any())).thenReturn(Optional.empty());
        sut = new LateEntryServiceImpl(dayRepository, policy, journalService);
    }

    @Test
    void checkOperation_saleOfALockedDay_isRefusedAndSaysWhatToDo() {
        // Arrange
        when(dayRepository.findByBusinessDate(TODAY.minusDays(1))).thenReturn(Optional.of(closed(TODAY.minusDays(1))));

        // Act + Assert
        assertThatThrownBy(() -> sut.checkOperation(YESTERDAY_EVENING, false))
                .isInstanceOf(LateEntryException.class)
                .hasMessageContainingAll("23/12/2026 à 18:42", "déjà clôturée", "24/12/2026", "abandonner");
    }

    @Test
    void checkOperation_saleOfAPastDayStillOpen_isRefusedToo() {
        assertThatThrownBy(() -> sut.checkOperation(YESTERDAY_EVENING, false))
                .isInstanceOf(LateEntryException.class)
                .hasMessageContaining("cette journée est passée");
    }

    @Test
    void checkOperation_acceptedOrMadeToday_passes() {
        assertThatCode(() -> sut.checkOperation(YESTERDAY_EVENING, true)).doesNotThrowAnyException();
        assertThatCode(() -> sut.checkOperation(JUST_AFTER_MIDNIGHT, false)).doesNotThrowAnyException();
    }

    @Test
    void checkOperation_dateInTheFuture_passesAsADirectEntry() {
        assertThatCode(() -> sut.checkOperation(JUST_AFTER_MIDNIGHT.plusSeconds(86_400), false))
                .doesNotThrowAnyException();
    }

    @Test
    void checkOperation_madeTodayOnceTheDayIsLocked_saysItIsNotCounted() {
        // Arrange
        when(dayRepository.findByBusinessDate(TODAY)).thenReturn(Optional.of(closed(TODAY)));

        // Act + Assert
        assertThatThrownBy(() -> sut.checkOperation(JUST_AFTER_MIDNIGHT, false))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("elle n'y est pas comptée");
    }

    @Test
    void checkDayStep_ofAnotherDay_isRefusedWhateverTheAgreement() {
        assertThatThrownBy(() -> sut.checkDayStep(YESTERDAY_EVENING))
                .isInstanceOf(LateEntryException.class)
                .hasMessageContaining("refaites-la");
        assertThatCode(() -> sut.checkDayStep(JUST_AFTER_MIDNIGHT)).doesNotThrowAnyException();
    }

    @Test
    void traceAccepted_entryOfAnotherDay_tellsBothDaysInTheJournal() {
        // Arrange
        var key = UUID.randomUUID();

        // Act
        sut.traceAccepted(key, YESTERDAY_EVENING);

        // Assert
        verify(journalService)
                .record(
                        JournalAction.CREATE,
                        "SYNC_ENTRY",
                        key,
                        "Saisie du 23/12/2026 à 18:42 envoyée après une coupure, comptée sur la journée du 24/12/2026");
    }

    @Test
    void traceAccepted_entryOfToday_leavesNoTrace() {
        // Act
        sut.traceAccepted(UUID.randomUUID(), JUST_AFTER_MIDNIGHT);

        // Assert
        verify(journalService, never()).record(any(), any(), any(), any());
    }

    private static BusinessDay closed(LocalDate date) {
        var day = BusinessDay.open(date);
        day.close();
        return day;
    }
}
