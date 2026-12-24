package org.vvs.valimbavaka.feature.dayclosing.service.impl;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.vvs.valimbavaka.core.exception.BusinessException;
import org.vvs.valimbavaka.core.exception.ConflictException;
import org.vvs.valimbavaka.feature.day.domain.DayStatus;
import org.vvs.valimbavaka.feature.day.service.BusinessDayService;
import org.vvs.valimbavaka.feature.dayclosing.domain.ClosedDay;
import org.vvs.valimbavaka.feature.dayclosing.domain.ClosingGapReason;
import org.vvs.valimbavaka.feature.dayclosing.domain.CountAuthor;
import org.vvs.valimbavaka.feature.dayclosing.domain.CountResult;
import org.vvs.valimbavaka.feature.dayclosing.domain.DayClosingCount;
import org.vvs.valimbavaka.feature.dayclosing.dto.ClosingLineRDto;
import org.vvs.valimbavaka.feature.dayclosing.dto.ClosingLocationRDto;
import org.vvs.valimbavaka.feature.dayclosing.dto.DayClosingRDto;
import org.vvs.valimbavaka.feature.dayclosing.repository.DayClosingCountRepository;
import org.vvs.valimbavaka.feature.dayclosing.service.DayClosingService;
import org.vvs.valimbavaka.feature.dayclosing.service.DayClosingViewService;
import org.vvs.valimbavaka.feature.journal.domain.JournalAction;
import org.vvs.valimbavaka.feature.journal.service.JournalService;
import org.vvs.valimbavaka.feature.stock.domain.StockMovementCommand;
import org.vvs.valimbavaka.feature.stock.domain.StockMovementType;

@ExtendWith(MockitoExtension.class)
class DayClosingLockServiceImplTest {

    private static final Instant NOW = Instant.parse("2026-11-11T18:00:00Z");
    private static final Instant EARLIER = NOW.minusSeconds(3600);
    private static final UUID DAY_ID = UUID.randomUUID();
    private static final UUID STORE_ID = UUID.randomUUID();
    private static final UUID SOAP_ID = UUID.randomUUID();
    private static final UUID OIL_ID = UUID.randomUUID();

    @Mock
    private BusinessDayService businessDayService;

    @Mock
    private DayClosingService dayClosingService;

    @Mock
    private DayClosingViewService viewService;

    @Mock
    private DayClosingCountRepository countRepository;

    @Mock
    private ClosingCashFreezer cashFreezer;

    @Mock
    private ClosingStockCorrector stockCorrector;

    @Mock
    private ClosingGapRecorder gapRecorder;

    @Mock
    private JournalService journalService;

    private DayClosingLockServiceImpl sut;

    @BeforeEach
    void setUp() {
        sut = new DayClosingLockServiceImpl(
                businessDayService,
                dayClosingService,
                viewService,
                countRepository,
                cashFreezer,
                stockCorrector,
                gapRecorder,
                journalService);
    }

    @Test
    void lock_everyLineCountedAndJustified_closesTheDayAndWritesOneJournalLine() {
        // Arrange: soap 10 theoretical, 8 counted with a reason; oil 5 theoretical, 5 counted
        stubClosing(line(SOAP_ID, "ART-0031", "10"), line(OIL_ID, "ART-0032", "5"));
        stubSaved(saved(SOAP_ID, "10", "8", ClosingGapReason.LOSS), saved(OIL_ID, "5", "5", null));

        // Act
        sut.lock(null);

        // Assert
        var order = inOrder(businessDayService, journalService);
        order.verify(businessDayService).lockOpenDay(null);
        order.verify(businessDayService).closeDay(null);
        var description = ArgumentCaptor.forClass(String.class);
        order.verify(journalService)
                .record(any(JournalAction.class), any(String.class), any(UUID.class), description.capture());
        var expected =
                "Clôture de la journée du 11/11/2026 : 2 ligne(s) comptée(s), 1 écart(s) (ART-0031 -2 Vol ou perte)";
        assertThat(description.getValue()).isEqualTo(expected);
    }

    @Test
    void lock_gapCounted_bringsTheStockToTheCountAndSaysSoInTheJournal() {
        // Arrange: 8 soaps counted for 10 in stock
        stubClosing(line(SOAP_ID, "ART-0031", "10"));
        stubSaved(saved(SOAP_ID, "10", "8", ClosingGapReason.LOSS));
        var correction =
                new StockMovementCommand(SOAP_ID, STORE_ID, StockMovementType.INVENTORY, new BigDecimal("-2"), DAY_ID);
        when(stockCorrector.correct(LocalDate.of(2026, 11, 11), List.of(new ClosingCorrection(correction, EARLIER))))
                .thenReturn(1);

        // Act
        sut.lock(null);

        // Assert
        var description = ArgumentCaptor.forClass(String.class);
        verify(journalService)
                .record(any(JournalAction.class), any(String.class), any(UUID.class), description.capture());
        assertThat(description.getValue()).endsWith("(ART-0031 -2 Vol ou perte), stock corrigé pour 1 ligne(s)");
    }

    @Test
    void lock_everyLineCounted_freezesTheCashBeforeClosingTheDay() {
        // Arrange
        stubClosing(line(SOAP_ID, "ART-0031", "10"));
        stubSaved(saved(SOAP_ID, "10", "10", null));

        // Act
        sut.lock(null);

        // Assert
        var order = inOrder(cashFreezer, businessDayService);
        order.verify(cashFreezer).freeze(DAY_ID, LocalDate.of(2026, 11, 11));
        order.verify(businessDayService).closeDay(null);
    }

    @Test
    void lock_cashNotCounted_throwsBusinessExceptionAndLeavesTheDayOpen() {
        // Arrange
        stubClosing(line(SOAP_ID, "ART-0031", "10"));
        stubSaved(saved(SOAP_ID, "10", "10", null));
        doThrow(new BusinessException("Comptez les espèces avant le verrouillage : Boutique."))
                .when(cashFreezer)
                .freeze(any(), any());

        // Act + Assert
        assertThatThrownBy(() -> sut.lock(null))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("Boutique");
        verify(businessDayService, never()).closeDay(null);
        verifyNoInteractions(journalService);
    }

    @Test
    void lock_lineNotCounted_throwsBusinessExceptionAndClosesNothing() {
        // Arrange: oil has no count
        stubClosing(line(SOAP_ID, "ART-0031", "10"), line(OIL_ID, "ART-0032", "5"));
        stubSaved(saved(SOAP_ID, "10", "10", null));

        // Act + Assert
        assertThatThrownBy(() -> sut.lock(null))
                .isInstanceOf(BusinessException.class)
                .hasMessage("Toutes les lignes doivent être comptées avant le verrouillage : ART-0032.");
        verify(businessDayService, never()).closeDay(null);
        verifyNoInteractions(journalService);
    }

    @Test
    void lock_stockMovedAfterTheCount_asksToCountAgainAndClosesNothing() {
        // Arrange: 8 counted against 10 with a reason, then 5 units transferred to the store
        stubClosing(line(SOAP_ID, "ART-0031", "15"), line(OIL_ID, "ART-0032", "5"));
        stubSaved(saved(SOAP_ID, "10", "8", ClosingGapReason.BREAKAGE), saved(OIL_ID, "5", "5", null));

        // Act + Assert
        assertThatThrownBy(() -> sut.lock(null))
                .isInstanceOf(BusinessException.class)
                .hasMessage("Le stock a bougé depuis le comptage, recomptez : ART-0031.");
        verify(businessDayService, never()).closeDay(null);
        verifyNoInteractions(stockCorrector, gapRecorder, journalService);
    }

    @Test
    void lock_blindCountNotRepeated_asksToCountAgain() {
        // Arrange
        stubClosing(line(SOAP_ID, "ART-0031", "10"));
        var author = new CountAuthor(UUID.randomUUID(), true);
        var first = new CountResult(new BigDecimal("8"), BigDecimal.TEN, null, null, EARLIER, author);
        stubSaved(DayClosingCount.create(DAY_ID, STORE_ID, SOAP_ID, first));

        // Act + Assert
        assertThatThrownBy(() -> sut.lock(null))
                .isInstanceOf(BusinessException.class)
                .hasMessage("Articles à recompter avant le verrouillage : ART-0031.");
        verify(businessDayService, never()).closeDay(null);
    }

    @Test
    void lock_gapWithoutReason_isRefusedNamingTheArticle() {
        // Arrange
        stubClosing(line(SOAP_ID, "ART-0031", "10"));
        stubSaved(saved(SOAP_ID, "10", "8", null));

        // Act + Assert
        assertThatThrownBy(() -> sut.lock(null))
                .isInstanceOf(BusinessException.class)
                .hasMessage("Un motif est obligatoire pour chaque écart : ART-0031.");
        verify(businessDayService, never()).closeDay(null);
        verifyNoInteractions(journalService);
    }

    @Test
    void lock_gapCounted_keepsItForTheAdministrator() {
        // Arrange
        stubClosing(line(SOAP_ID, "ART-0031", "10"));
        var count = saved(SOAP_ID, "10", "8", ClosingGapReason.LOSS);
        stubSaved(count);

        // Act
        sut.lock(null);

        // Assert
        verify(gapRecorder).record(new ClosedDay(DAY_ID, LocalDate.of(2026, 11, 11)), List.of(count), List.of());
    }

    @Test
    void lock_moreThanTenNotCounted_listsTenAndCountsTheOthers() {
        // Arrange
        var lines = new ArrayList<ClosingLineRDto>();
        for (var i = 1; i <= 12; i++) {
            lines.add(line(UUID.randomUUID(), "ART-%04d".formatted(i), "1"));
        }
        stubClosing(lines.toArray(ClosingLineRDto[]::new));
        stubSaved();

        // Act + Assert
        assertThatThrownBy(() -> sut.lock(null))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("ART-0010 et 2 autre(s).");
    }

    @Test
    void lock_dayNotOpen_propagatesTheConflictAndReadsNothing() {
        // Arrange
        var closed = new ConflictException("La journée du 11/11/2026 est déjà clôturée.");
        when(businessDayService.lockOpenDay(null)).thenThrow(closed);

        // Act + Assert
        assertThatThrownBy(() -> sut.lock(null)).isInstanceOf(ConflictException.class);
        verifyNoInteractions(dayClosingService, countRepository, journalService);
    }

    @Test
    void lock_emptyReconciliation_closesTheDay() {
        // Arrange
        stubClosing();
        stubSaved();

        // Act
        sut.lock(null);

        // Assert
        verify(businessDayService).closeDay(null);
    }

    private void stubClosing(ClosingLineRDto... lines) {
        var store = new ClosingLocationRDto(STORE_ID, "STORE", "Boutique", List.of(lines));
        var closing = new DayClosingRDto(DAY_ID, LocalDate.of(2026, 11, 11), DayStatus.OPEN, List.of(store));
        when(dayClosingService.getClosing(null)).thenReturn(closing);
    }

    private void stubSaved(DayClosingCount... counts) {
        when(countRepository.findByBusinessDayId(DAY_ID)).thenReturn(List.of(counts));
    }

    private static DayClosingCount saved(UUID articleId, String theoretical, String counted, ClosingGapReason reason) {
        var result = new CountResult(new BigDecimal(counted), new BigDecimal(theoretical), reason, EARLIER);
        return DayClosingCount.create(DAY_ID, STORE_ID, articleId, result);
    }

    private static ClosingLineRDto line(UUID articleId, String reference, String theoretical) {
        var quantity = new BigDecimal(theoretical);
        return new ClosingLineRDto(
                articleId,
                reference,
                "Article " + reference,
                BigDecimal.ZERO,
                BigDecimal.ZERO,
                quantity,
                BigDecimal.ZERO,
                BigDecimal.ZERO,
                BigDecimal.ZERO,
                BigDecimal.ZERO,
                BigDecimal.ZERO,
                quantity,
                quantity,
                BigDecimal.ZERO,
                null,
                null);
    }
}
