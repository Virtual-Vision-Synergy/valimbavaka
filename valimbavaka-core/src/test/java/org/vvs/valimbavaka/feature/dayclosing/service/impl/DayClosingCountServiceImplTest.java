package org.vvs.valimbavaka.feature.dayclosing.service.impl;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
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
import java.util.Set;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.vvs.valimbavaka.core.exception.BusinessException;
import org.vvs.valimbavaka.core.exception.ConflictException;
import org.vvs.valimbavaka.core.exception.NotFoundException;
import org.vvs.valimbavaka.feature.article.domain.ArticleType;
import org.vvs.valimbavaka.feature.article.domain.ArticleUnit;
import org.vvs.valimbavaka.feature.article.dto.ArticleRDto;
import org.vvs.valimbavaka.feature.article.service.ArticleService;
import org.vvs.valimbavaka.feature.day.domain.DayStatus;
import org.vvs.valimbavaka.feature.day.service.BusinessDayService;
import org.vvs.valimbavaka.feature.dayclosing.domain.ClosingCountStatus;
import org.vvs.valimbavaka.feature.dayclosing.domain.ClosingGapReason;
import org.vvs.valimbavaka.feature.dayclosing.domain.CountAuthor;
import org.vvs.valimbavaka.feature.dayclosing.domain.CountResult;
import org.vvs.valimbavaka.feature.dayclosing.domain.DayClosingCount;
import org.vvs.valimbavaka.feature.dayclosing.dto.ClosingCountWDto;
import org.vvs.valimbavaka.feature.dayclosing.dto.ClosingLineRDto;
import org.vvs.valimbavaka.feature.dayclosing.dto.ClosingLocationRDto;
import org.vvs.valimbavaka.feature.dayclosing.dto.DayClosingCountsWDto;
import org.vvs.valimbavaka.feature.dayclosing.dto.DayClosingRDto;
import org.vvs.valimbavaka.feature.dayclosing.dto.DayClosingViewRDto;
import org.vvs.valimbavaka.feature.dayclosing.repository.DayClosingCountRepository;
import org.vvs.valimbavaka.feature.dayclosing.service.DayClosingService;
import org.vvs.valimbavaka.feature.dayclosing.service.DayClosingViewService;
import org.vvs.valimbavaka.feature.journal.domain.JournalAction;
import org.vvs.valimbavaka.feature.journal.service.JournalService;

@ExtendWith(MockitoExtension.class)
class DayClosingCountServiceImplTest {

    private static final Instant NOW = Instant.parse("2026-11-11T10:00:00Z");
    private static final Instant EARLIER = NOW.minusSeconds(600);
    private static final UUID DAY_ID = UUID.randomUUID();
    private static final UUID STORE_ID = UUID.randomUUID();
    private static final UUID SOAP_ID = UUID.randomUUID();
    private static final UUID OIL_ID = UUID.randomUUID();
    private static final UUID USER_ID = UUID.randomUUID();

    @Mock
    private BusinessDayService businessDayService;

    @Mock
    private DayClosingService dayClosingService;

    @Mock
    private DayClosingViewService viewService;

    @Mock
    private DayClosingCountRepository countRepository;

    @Mock
    private ArticleService articleService;

    @Mock
    private ClosingAuthor closingAuthor;

    @Mock
    private JournalService journalService;

    private DayClosingCountServiceImpl sut;

    @BeforeEach
    void setUp() {
        sut = new DayClosingCountServiceImpl(
                businessDayService,
                dayClosingService,
                viewService,
                countRepository,
                articleService,
                closingAuthor,
                journalService,
                Clock.fixed(NOW, ZoneOffset.UTC));
        lenient().when(closingAuthor.current()).thenReturn(new CountAuthor(USER_ID, true));
    }

    @Test
    void saveCounts_gapWithoutReason_isSavedAndWaitsForIt() {
        // Arrange: 10 expected, 8 counted, no reason
        stubClosing(DayStatus.OPEN, line(SOAP_ID, "ART-0031", "10"));
        stubNoSavedCount();

        // Act
        sut.saveCounts(null, request(count(SOAP_ID, "8", null)));

        // Assert
        var saved = savedCounts().getFirst();
        assertThat(saved.status(BigDecimal.TEN)).isEqualTo(ClosingCountStatus.UNEXPLAINED);
        assertThat(saved.getCountedBy()).isEqualTo(USER_ID);
    }

    @Test
    void saveCounts_sellerWithAMissingArticle_savesTheReasonWithoutNote() {
        // Arrange
        signInSeller();
        stubNoSavedCount();

        // Act
        sut.saveCounts(null, request(explained("8", ClosingGapReason.LOSS, null)));

        // Assert
        var saved = savedCounts().getFirst();
        assertThat(saved.status(BigDecimal.TEN)).isEqualTo(ClosingCountStatus.EXPLAINED);
        assertThat(saved.getReason()).isEqualTo(ClosingGapReason.LOSS);
    }

    @ParameterizedTest
    @EnumSource(
            value = ClosingGapReason.class,
            names = {"ENTRY_ERROR", "SAMPLE", "OTHER"})
    void saveCounts_sellerWithAnotherReasonForAMissingArticle_isRefused(ClosingGapReason reason) {
        // Arrange
        signInSeller();
        var request = request(explained("8", reason, "erreur"));

        // Act + Assert
        assertThatThrownBy(() -> sut.saveCounts(null, request))
                .isInstanceOf(BusinessException.class)
                .hasMessage("Il manque des articles : choisissez « Casse » ou « Vol ou perte » : ART-0031.");
        verify(countRepository, never()).saveAll(anyList());
    }

    @Test
    void saveCounts_sellerWithOneArticleTooMany_mustChooseOtherAndSayWhy() {
        // Arrange
        signInSeller();
        stubNoSavedCount();
        var broken = request(explained("11", ClosingGapReason.BREAKAGE, "cassé"));
        var silent = request(explained("11", ClosingGapReason.OTHER, "  "));

        // Act + Assert
        assertThatThrownBy(() -> sut.saveCounts(null, broken))
                .hasMessage("Il y a des articles en trop : choisissez « Autre » et dites pourquoi : ART-0031.");
        assertThatThrownBy(() -> sut.saveCounts(null, silent))
                .hasMessage("Écrivez ce qui s'est passé pour expliquer l'écart : ART-0031.");
        sut.saveCounts(null, request(explained("11", ClosingGapReason.OTHER, "retrouvé en réserve")));
        assertThat(savedCounts().getFirst().getNote()).isEqualTo("retrouvé en réserve");
    }

    @Test
    void saveCounts_sellerReasonWithoutGap_isIgnored() {
        // Arrange
        signInSeller();
        stubNoSavedCount();

        // Act
        sut.saveCounts(null, request(explained("10", ClosingGapReason.SAMPLE, null)));

        // Assert
        assertThat(savedCounts().getFirst().getReason()).isNull();
    }

    @Test
    void saveCounts_fractionOfAPiece_isRefusedNamingTheArticle() {
        // Arrange
        stubClosing(DayStatus.OPEN, line(SOAP_ID, "ART-0031", "10"));
        when(articleService.getArticlesByIds(Set.of(SOAP_ID))).thenReturn(List.of(piece(SOAP_ID, "ART-0031")));

        // Act + Assert
        assertThatThrownBy(() -> sut.saveCounts(null, request(count(SOAP_ID, "9.5", null))))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("ART-0031");
        verify(countRepository, never()).saveAll(anyList());
    }

    @Test
    void saveCounts_gapWithReason_savesTheCountWithTheTheoreticalFrozenAndWritesTheJournal() {
        // Arrange
        stubClosing(DayStatus.OPEN, line(SOAP_ID, "ART-0031", "10"));
        stubNoSavedCount();

        // Act
        sut.saveCounts(null, request(count(SOAP_ID, "8", ClosingGapReason.BREAKAGE)));

        // Assert
        var saved = savedCounts().getFirst();
        assertThat(saved.getBusinessDayId()).isEqualTo(DAY_ID);
        assertThat(saved.getLocationId()).isEqualTo(STORE_ID);
        assertThat(saved.getArticleId()).isEqualTo(SOAP_ID);
        assertThat(saved.getCountedQuantity()).isEqualByComparingTo("8");
        assertThat(saved.getTheoreticalQuantity()).isEqualByComparingTo("10");
        assertThat(saved.getReason()).isEqualTo(ClosingGapReason.BREAKAGE);
        assertThat(saved.getCountedAt()).isEqualTo(NOW);
        verify(journalService)
                .record(
                        JournalAction.UPDATE,
                        "BUSINESS_DAY",
                        DAY_ID,
                        "Comptage de clôture du 11/11/2026 : 1 ligne(s) enregistrée(s), dont 1 écart(s)");
    }

    @Test
    void saveCounts_countEqualToTheTheoretical_needsNoReasonAndIgnoresOneSent() {
        // Arrange
        stubClosing(DayStatus.OPEN, line(SOAP_ID, "ART-0031", "10"), line(OIL_ID, "ART-0032", "5"));
        stubNoSavedCount();

        // Act
        sut.saveCounts(null, request(count(SOAP_ID, "10.000", null), count(OIL_ID, "5", ClosingGapReason.LOSS)));

        // Assert
        assertThat(savedCounts()).hasSize(2).allSatisfy(count -> {
            assertThat(count.hasGap()).isFalse();
            assertThat(count.getReason()).isNull();
        });
    }

    @Test
    void saveCounts_recountOfASavedLine_replacesTheCountAndClearsTheReasonWithoutGap() {
        // Arrange
        stubClosing(DayStatus.OPEN, line(SOAP_ID, "ART-0031", "10"));
        var before = new CountResult(new BigDecimal("8"), new BigDecimal("10"), ClosingGapReason.LOSS, EARLIER);
        var previous = DayClosingCount.create(DAY_ID, STORE_ID, SOAP_ID, before);
        when(countRepository.findByBusinessDayId(DAY_ID)).thenReturn(List.of(previous));
        when(countRepository.saveAll(anyList())).thenAnswer(call -> call.getArgument(0));

        // Act
        sut.saveCounts(null, request(count(SOAP_ID, "10", null)));

        // Assert
        assertThat(savedCounts()).containsExactly(previous);
        assertThat(previous.getCountedQuantity()).isEqualByComparingTo("10");
        assertThat(previous.getReason()).isNull();
        assertThat(previous.getCountedAt()).isEqualTo(NOW);
    }

    @Test
    void saveCounts_sameCountSentAgain_savesNothingAndWritesNoJournalLine() {
        // Arrange
        stubClosing(DayStatus.OPEN, line(SOAP_ID, "ART-0031", "10"));
        var before = new CountResult(new BigDecimal("8"), new BigDecimal("10"), ClosingGapReason.LOSS, EARLIER);
        var previous = DayClosingCount.create(DAY_ID, STORE_ID, SOAP_ID, before);
        when(countRepository.findByBusinessDayId(DAY_ID)).thenReturn(List.of(previous));
        when(countRepository.saveAll(anyList())).thenAnswer(call -> call.getArgument(0));

        // Act
        sut.saveCounts(null, request(count(SOAP_ID, "8.0", ClosingGapReason.LOSS)));

        // Assert
        assertThat(savedCounts()).isEmpty();
        assertThat(previous.getCountedAt()).isEqualTo(EARLIER);
        verifyNoInteractions(journalService);
    }

    @Test
    void saveCounts_lineNotInTodaysClosing_throwsNotFound() {
        // Arrange
        stubClosing(DayStatus.OPEN, line(SOAP_ID, "ART-0031", "10"));

        // Act + Assert
        assertThatThrownBy(() -> sut.saveCounts(null, request(count(UUID.randomUUID(), "1", null))))
                .isInstanceOf(NotFoundException.class);
        verify(countRepository, never()).saveAll(anyList());
    }

    @Test
    void saveCounts_sameLineTwice_throwsBusinessException() {
        // Arrange
        stubClosing(DayStatus.OPEN, line(SOAP_ID, "ART-0031", "10"));
        var request = request(count(SOAP_ID, "10", null), count(SOAP_ID, "9", null));

        // Act + Assert
        assertThatThrownBy(() -> sut.saveCounts(null, request))
                .isInstanceOf(BusinessException.class)
                .hasMessage("Un article ne peut être compté qu'une fois par emplacement : ART-0031.");
    }

    @Test
    void saveCounts_closedDay_throwsConflict() {
        // Arrange
        stubClosing(DayStatus.CLOSED, line(SOAP_ID, "ART-0031", "10"));

        // Act + Assert
        assertThatThrownBy(() -> sut.saveCounts(null, request(count(SOAP_ID, "10", null))))
                .isInstanceOf(ConflictException.class)
                .hasMessage("La journée du 11/11/2026 est déjà clôturée.");
        verify(countRepository, never()).saveAll(anyList());
    }

    @Test
    void saveCounts_dayNotOpened_propagatesTheConflictOfTheReconciliation() {
        // Arrange
        var notOpened = new ConflictException("La journée du 11/11/2026 n'est pas ouverte.");
        when(dayClosingService.getClosing(null)).thenThrow(notOpened);

        // Act + Assert
        assertThatThrownBy(() -> sut.saveCounts(null, request(count(SOAP_ID, "10", null))))
                .isInstanceOf(ConflictException.class);
        verifyNoInteractions(countRepository, journalService);
    }

    @Test
    void saveCounts_saved_returnsTheClosingReadAfterTheSave() {
        // Arrange
        stubClosing(DayStatus.OPEN, line(SOAP_ID, "ART-0031", "10"));
        stubNoSavedCount();
        var view = new DayClosingViewRDto(DAY_ID, LocalDate.of(2026, 11, 11), DayStatus.OPEN, List.of());
        when(viewService.getView(null)).thenReturn(view);

        // Act
        var result = sut.saveCounts(null, request(count(SOAP_ID, "10", null)));

        // Assert
        assertThat(result).isSameAs(view);
        verify(journalService).record(eq(JournalAction.UPDATE), anyString(), any(UUID.class), anyString());
    }

    /** A seller counts, 10 units of ART-0031 expected. */
    private void signInSeller() {
        when(closingAuthor.current()).thenReturn(new CountAuthor(USER_ID, false));
        stubClosing(DayStatus.OPEN, line(SOAP_ID, "ART-0031", "10"));
    }

    private void stubNoSavedCount() {
        when(countRepository.findByBusinessDayId(DAY_ID)).thenReturn(List.of());
        when(countRepository.saveAll(anyList())).thenAnswer(call -> call.getArgument(0));
    }

    @SuppressWarnings("unchecked")
    private List<DayClosingCount> savedCounts() {
        var captor = ArgumentCaptor.forClass(List.class);
        verify(countRepository).saveAll(captor.capture());
        return (List<DayClosingCount>) captor.getValue();
    }

    private void stubClosing(DayStatus status, ClosingLineRDto... lines) {
        var store = new ClosingLocationRDto(STORE_ID, "STORE", "Boutique", List.of(lines));
        var closing = new DayClosingRDto(DAY_ID, LocalDate.of(2026, 11, 11), status, List.of(store));
        when(dayClosingService.getClosing(null)).thenReturn(closing);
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
                null,
                null);
    }

    private static ClosingCountWDto count(UUID articleId, String counted, ClosingGapReason reason) {
        return new ClosingCountWDto(STORE_ID, articleId, new BigDecimal(counted), reason);
    }

    private static ClosingCountWDto explained(String counted, ClosingGapReason reason, String note) {
        return new ClosingCountWDto(STORE_ID, SOAP_ID, new BigDecimal(counted), reason, note);
    }

    private static ArticleRDto piece(UUID id, String code) {
        return new ArticleRDto(
                id,
                code,
                "Article " + code,
                null,
                ArticleType.FINISHED,
                null,
                ArticleUnit.PIECE,
                null,
                BigDecimal.ONE,
                BigDecimal.ZERO,
                null,
                true,
                EARLIER,
                EARLIER,
                0);
    }

    private static DayClosingCountsWDto request(ClosingCountWDto... counts) {
        return new DayClosingCountsWDto(List.of(counts));
    }
}
