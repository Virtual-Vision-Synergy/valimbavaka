package org.vvs.valimbavaka.feature.dayclosing.service.impl;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.vvs.valimbavaka.core.exception.BusinessException;
import org.vvs.valimbavaka.feature.dayclosing.domain.CashCount;
import org.vvs.valimbavaka.feature.dayclosing.domain.CashTotals;
import org.vvs.valimbavaka.feature.dayclosing.domain.CountAuthor;
import org.vvs.valimbavaka.feature.dayclosing.domain.DayClosingCash;
import org.vvs.valimbavaka.feature.dayclosing.repository.DayClosingCashRepository;
import org.vvs.valimbavaka.feature.journal.domain.JournalAction;
import org.vvs.valimbavaka.feature.journal.service.JournalService;
import org.vvs.valimbavaka.feature.referential.dto.StockLocationRDto;
import org.vvs.valimbavaka.feature.referential.service.ReferentialService;
import org.vvs.valimbavaka.shared.dto.PageResponse;

@ExtendWith(MockitoExtension.class)
class ClosingCashFreezerTest {

    private static final LocalDate TODAY = LocalDate.of(2026, 12, 21);
    private static final UUID DAY_ID = UUID.randomUUID();
    private static final StockLocationRDto STORE = new StockLocationRDto(UUID.randomUUID(), "STORE", "Boutique");
    private static final StockLocationRDto DELIVERY = new StockLocationRDto(UUID.randomUUID(), "DELIVERY", "Livraison");

    @Mock
    private ReferentialService referentialService;

    @Mock
    private ClosingCashReader reader;

    @Mock
    private DayClosingCashRepository cashRepository;

    @Mock
    private ClosingAuthor closingAuthor;

    @Mock
    private JournalService journalService;

    private ClosingCashFreezer sut;

    @BeforeEach
    void setUp() {
        sut = new ClosingCashFreezer(referentialService, reader, cashRepository, closingAuthor, journalService);
        lenient().when(closingAuthor.current()).thenReturn(new CountAuthor(null, false));
        when(referentialService.getStockLocations(any()))
                .thenReturn(new PageResponse<>(List.of(DELIVERY, STORE), 1, 100, 2, 1));
    }

    @Test
    void freeze_expectedCashNotCounted_throwsBusinessExceptionNamingTheLocationAndSavesNothing() {
        // Arrange
        when(reader.totals(TODAY)).thenReturn(Map.of(DELIVERY.id(), totals("5000", "0")));
        when(reader.saved(DAY_ID)).thenReturn(Map.of());

        // Act + Assert
        assertThatThrownBy(() -> sut.freeze(DAY_ID, TODAY))
                .isInstanceOf(BusinessException.class)
                .hasMessage("Comptez les espèces avant le verrouillage : Livraison.");
        verify(cashRepository, never()).saveAll(any());
        verifyNoInteractions(journalService);
    }

    @Test
    void freeze_saleAfterTheCount_asksToCountTheTillAgain() {
        // Arrange: 480 000 counted, then another sale of 6 500
        when(reader.totals(TODAY)).thenReturn(Map.of(STORE.id(), totals("486500.00", "20000")));
        when(reader.saved(DAY_ID)).thenReturn(Map.of(STORE.id(), counted(STORE, "480000", "480000")));

        // Act + Assert
        assertThatThrownBy(() -> sut.freeze(DAY_ID, TODAY))
                .isInstanceOf(BusinessException.class)
                .hasMessage("La caisse est à recompter avant le verrouillage : Boutique.");
        verify(cashRepository, never()).saveAll(any());
    }

    @Test
    void freeze_gapCountedByTheAdministrator_isTracedWithoutAskingWhy() {
        // Arrange
        var store = counted(STORE, "486500", "485000");
        when(reader.totals(TODAY)).thenReturn(Map.of(STORE.id(), totals("486500.00", "20000")));
        when(reader.saved(DAY_ID)).thenReturn(Map.of(STORE.id(), store));

        // Act
        var lines = sut.freeze(DAY_ID, TODAY);

        // Assert
        assertThat(lines).contains(store);
        assertThat(store.getOtherMethodsAmount()).isEqualByComparingTo("20000");
        verify(journalService)
                .record(
                        JournalAction.UPDATE,
                        "BUSINESS_DAY",
                        DAY_ID,
                        "Caisse de la journée du 21/12/2026 : "
                                + "Boutique attendu 486500 Ar, compté 485000 Ar, écart -1500 Ar");
    }

    @Test
    void freeze_blindUserWithAnUnexplainedGap_isRefused() {
        // Arrange
        when(closingAuthor.current()).thenReturn(new CountAuthor(UUID.randomUUID(), true));
        when(reader.totals(TODAY)).thenReturn(Map.of(STORE.id(), totals("486500", "0")));
        when(reader.saved(DAY_ID)).thenReturn(Map.of(STORE.id(), counted(STORE, "486500", "485000")));

        // Act + Assert
        assertThatThrownBy(() -> sut.freeze(DAY_ID, TODAY))
                .hasMessage("Expliquez l'écart de caisse avant le verrouillage : Boutique.");
    }

    @Test
    void freeze_cashExpenses_areFrozenAndNamedInTheJournal() {
        // Arrange: 200 000 sold, 25 000 spent (DEP-01)
        var store = counted(STORE, "175000", "175000");
        var totals =
                new CashTotals(BigDecimal.ZERO, new BigDecimal("200000"), BigDecimal.ZERO, new BigDecimal("25000"));
        when(reader.totals(TODAY)).thenReturn(Map.of(STORE.id(), totals));
        when(reader.saved(DAY_ID)).thenReturn(Map.of(STORE.id(), store));

        // Act
        sut.freeze(DAY_ID, TODAY);

        // Assert
        assertThat(store.getExpectedAmount()).isEqualByComparingTo("175000");
        assertThat(store.getExpensesAmount()).isEqualByComparingTo("25000");
        verify(journalService)
                .record(
                        JournalAction.UPDATE,
                        "BUSINESS_DAY",
                        DAY_ID,
                        "Caisse de la journée du 21/12/2026 : "
                                + "Boutique attendu 175000 Ar (dépenses 25000 Ar déduites), "
                                + "compté 175000 Ar, écart 0 Ar");
    }

    @Test
    void freeze_openingFloat_isExpectedFrozenAndNamedInTheJournal() {
        // Arrange: 50 000 left the evening before, 200 000 sold, 25 000 spent, 40 000 left for the next day
        var totals = new CashTotals(
                new BigDecimal("50000"), new BigDecimal("200000"), BigDecimal.ZERO, new BigDecimal("25000"));
        var store = DayClosingCash.create(DAY_ID, STORE.id(), totals);
        store.count(new CashCount(new BigDecimal("225000"), new BigDecimal("40000"), Instant.EPOCH, null), totals);
        when(reader.totals(TODAY)).thenReturn(Map.of(STORE.id(), totals));
        when(reader.saved(DAY_ID)).thenReturn(Map.of(STORE.id(), store));

        // Act
        sut.freeze(DAY_ID, TODAY);

        // Assert
        assertThat(store.getExpectedAmount()).isEqualByComparingTo("225000");
        assertThat(store.getOpeningFloatAmount()).isEqualByComparingTo("50000");
        verify(journalService)
                .record(
                        JournalAction.UPDATE,
                        "BUSINESS_DAY",
                        DAY_ID,
                        "Caisse de la journée du 21/12/2026 : "
                                + "Boutique attendu 225000 Ar (fond du matin 50000 Ar compris, "
                                + "dépenses 25000 Ar déduites), compté 225000 Ar, écart 0 Ar, fond laissé 40000 Ar");
    }

    @Test
    void freeze_openingFloatNotCounted_isRefusedEvenWithoutSale() {
        // Arrange
        when(reader.totals(TODAY)).thenReturn(Map.of(STORE.id(), CashTotals.ofOpeningFloat(new BigDecimal("50000"))));
        when(reader.saved(DAY_ID)).thenReturn(Map.of());

        // Act + Assert
        assertThatThrownBy(() -> sut.freeze(DAY_ID, TODAY)).hasMessageContaining("Boutique");
    }

    @Test
    void freeze_noCashExpectedAndNothingCounted_passesWithoutInventingACount() {
        // Arrange: only mobile money in the store
        when(reader.totals(TODAY)).thenReturn(Map.of(STORE.id(), totals("0.00", "9000")));
        when(reader.saved(DAY_ID)).thenReturn(Map.of());

        // Act
        sut.freeze(DAY_ID, TODAY);

        // Assert
        verify(cashRepository).saveAll(any());
        verifyNoInteractions(journalService);
    }

    @Test
    void freeze_refundsAboveTheSales_stillNeedsACount() {
        // Arrange
        when(reader.totals(TODAY)).thenReturn(Map.of(STORE.id(), totals("-3000", "0")));
        when(reader.saved(DAY_ID)).thenReturn(Map.of());

        // Act + Assert
        assertThatThrownBy(() -> sut.freeze(DAY_ID, TODAY)).hasMessageContaining("Boutique");
    }

    private static CashTotals totals(String expected, String other) {
        return new CashTotals(BigDecimal.ZERO, new BigDecimal(expected), new BigDecimal(other), BigDecimal.ZERO);
    }

    private static DayClosingCash counted(StockLocationRDto location, String expected, String amount) {
        var cash = DayClosingCash.create(DAY_ID, location.id(), totals(expected, "0"));
        var count = new CashCount(new BigDecimal(amount), null, Instant.parse("2026-12-21T15:00:00Z"), null);
        cash.count(count, totals(expected, "0"));
        return cash;
    }
}
