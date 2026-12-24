package org.vvs.valimbavaka.feature.stock.service.impl;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.vvs.valimbavaka.core.exception.ConflictException;
import org.vvs.valimbavaka.feature.article.dto.ArticleRDto;
import org.vvs.valimbavaka.feature.journal.domain.JournalAction;
import org.vvs.valimbavaka.feature.journal.domain.JournalEntry.Subject;
import org.vvs.valimbavaka.feature.journal.service.JournalService;
import org.vvs.valimbavaka.feature.stock.domain.StockMovement;
import org.vvs.valimbavaka.feature.stock.domain.StockMovementCommand;
import org.vvs.valimbavaka.feature.stock.domain.StockMovementType;
import org.vvs.valimbavaka.feature.stock.dto.StockMovementRDto;
import org.vvs.valimbavaka.feature.stock.mapper.StockMovementMapper;
import org.vvs.valimbavaka.feature.stock.repository.StockMovementRepository;

@ExtendWith(MockitoExtension.class)
class StockMovementServiceImplTest {

    private static final UUID ARTICLE_ID = UUID.randomUUID();
    private static final UUID LOCATION_ID = UUID.randomUUID();

    @Mock
    private StockMovementRepository stockMovementRepository;

    @Mock
    private StockMovementMapper stockMovementMapper;

    @Mock
    private JournalService journalService;

    @Mock
    private StockMovementPolicy policy;

    @Captor
    private ArgumentCaptor<List<Subject>> subjects;

    private StockMovementServiceImpl sut;

    @BeforeEach
    void setUp() {
        sut = new StockMovementServiceImpl(stockMovementRepository, stockMovementMapper, journalService, policy);
    }

    @Test
    void record_validMovement_savesItAndTracesItInTheJournal() {
        // Arrange
        var command = new StockMovementCommand(
                ARTICLE_ID, LOCATION_ID, StockMovementType.RECEIPT, new BigDecimal("12"), null);
        var saved = StockMovement.of(command);
        var expected = new StockMovementRDto(
                UUID.randomUUID(),
                ARTICLE_ID,
                LOCATION_ID,
                StockMovementType.RECEIPT,
                new BigDecimal("12"),
                null,
                Instant.parse("2026-10-29T08:00:00Z"));
        when(policy.check(List.of(command))).thenReturn(sheets());
        when(stockMovementRepository.save(any(StockMovement.class))).thenReturn(saved);
        when(stockMovementMapper.toRDto(saved)).thenReturn(expected);

        // Act
        var result = sut.record(command);

        // Assert
        assertThat(result).isSameAs(expected);
        verify(journalService)
                .recordAll(
                        JournalAction.CREATE,
                        List.of(new Subject(
                                "STOCK_MOVEMENT",
                                saved.getId(),
                                "Mouvement RECEIPT de l'article ART-0031 · Savon noir 100 g : 12")));
    }

    @Test
    void record_rejectedByThePolicy_savesNothingAndTracesNothing() {
        // Arrange
        var command =
                new StockMovementCommand(ARTICLE_ID, LOCATION_ID, StockMovementType.SALE, new BigDecimal("-5"), null);
        when(policy.check(List.of(command))).thenThrow(new ConflictException("Stock insuffisant"));

        // Act + Assert
        assertThatThrownBy(() -> sut.record(command)).isInstanceOf(ConflictException.class);
        verify(stockMovementRepository, never()).save(any());
        verifyNoInteractions(journalService);
    }

    @Test
    void recordAll_twoLegs_savesBothInOrderAndTracesThemInOneCall() {
        // Arrange
        var out = transferLeg(UUID.randomUUID(), "-2");
        var in = transferLeg(LOCATION_ID, "2");
        when(policy.check(List.of(out, in))).thenReturn(sheets());
        when(stockMovementRepository.save(any(StockMovement.class))).thenAnswer(call -> call.getArgument(0));

        // Act
        sut.recordAll(List.of(out, in));

        // Assert
        verify(stockMovementRepository, times(2)).save(any());
        verify(journalService).recordAll(eq(JournalAction.CREATE), subjects.capture());
        assertThat(subjects.getValue())
                .extracting(Subject::description)
                .containsExactly(
                        "Mouvement TRANSFER de l'article ART-0031 · Savon noir 100 g : -2",
                        "Mouvement TRANSFER de l'article ART-0031 · Savon noir 100 g : 2");
    }

    @Test
    void recordAll_nothingToMove_readsAndTracesNothing() {
        // Act + Assert
        assertThat(sut.recordAll(List.of())).isEmpty();
        verifyNoInteractions(policy, stockMovementRepository, journalService);
    }

    private static Map<UUID, ArticleRDto> sheets() {
        return Map.of(ARTICLE_ID, StockTestData.article(ARTICLE_ID, "ART-0031"));
    }

    private static StockMovementCommand transferLeg(UUID locationId, String quantity) {
        return new StockMovementCommand(
                ARTICLE_ID, locationId, StockMovementType.TRANSFER, new BigDecimal(quantity), null);
    }
}
