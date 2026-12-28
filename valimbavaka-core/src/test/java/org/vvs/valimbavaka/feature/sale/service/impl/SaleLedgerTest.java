package org.vvs.valimbavaka.feature.sale.service.impl;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;

import org.vvs.valimbavaka.core.exception.ConflictException;
import org.vvs.valimbavaka.feature.inventory.service.InventoryHoldService;
import org.vvs.valimbavaka.feature.journal.domain.JournalAction;
import org.vvs.valimbavaka.feature.journal.service.JournalService;
import org.vvs.valimbavaka.feature.promotion.service.PromotionService;
import org.vvs.valimbavaka.feature.sale.domain.PaymentMethod;
import org.vvs.valimbavaka.feature.sale.domain.PricedSaleLine;
import org.vvs.valimbavaka.feature.sale.domain.Sale;
import org.vvs.valimbavaka.feature.sale.domain.SaleCancelledEvent;
import org.vvs.valimbavaka.feature.sale.domain.SaleDiscount;
import org.vvs.valimbavaka.feature.sale.domain.SaleHeader;
import org.vvs.valimbavaka.feature.sale.domain.SaleRecordedEvent;
import org.vvs.valimbavaka.feature.sale.domain.SaleReplay;
import org.vvs.valimbavaka.feature.stock.domain.StockMovementCommand;
import org.vvs.valimbavaka.feature.stock.domain.StockMovementType;
import org.vvs.valimbavaka.feature.stock.service.StockMovementService;

@ExtendWith(MockitoExtension.class)
class SaleLedgerTest {

    private static final UUID STORE = UUID.randomUUID();
    private static final UUID SOAP = UUID.randomUUID();
    private static final UUID OIL = UUID.randomUUID();

    @Mock
    private InventoryHoldService inventoryHoldService;

    @Mock
    private StockMovementService stockMovementService;

    @Mock
    private JournalService journalService;

    @Mock
    private PromotionService promotionService;

    @Mock
    private ApplicationEventPublisher events;

    @Captor
    private ArgumentCaptor<List<StockMovementCommand>> movements;

    private SaleLedger sut;

    @BeforeEach
    void setUp() {
        sut = new SaleLedger(inventoryHoldService, stockMovementService, journalService, promotionService, events);
    }

    @Test
    void post_specialDiscount_isTracedInTheJournal() {
        // Arrange
        var header = new SaleHeader(
                UUID.randomUUID(),
                LocalDate.of(2026, 12, 24),
                UUID.randomUUID(),
                STORE,
                UUID.randomUUID(),
                PaymentMethod.CASH);
        var lines = List.of(new PricedSaleLine(SOAP, new BigDecimal("3"), new BigDecimal("8500"), null));
        var discount = SaleDiscount.NONE.plusSpecial(lines, new BigDecimal("1500"));
        var sale = Sale.record("VTE-0044", header, lines, discount);

        // Act
        sut.post(sale, "Boutique");

        // Assert
        verify(journalService)
                .record(
                        eq(JournalAction.CREATE),
                        eq("SALE"),
                        eq(sale.getId()),
                        eq(
                                "Vente VTE-0044 · Boutique · 1 article(s) · 24 000 Ar · Espèces · remise spéciale 1 500 Ar"));
    }

    @Test
    void post_offeredUnit_takesTheWholeQuantityOutOfTheStockAndTracesTheGift() {
        // Arrange
        var header = new SaleHeader(
                UUID.randomUUID(),
                LocalDate.of(2026, 12, 23),
                UUID.randomUUID(),
                STORE,
                UUID.randomUUID(),
                PaymentMethod.CASH);
        var line = new PricedSaleLine(SOAP, new BigDecimal("3"), BigDecimal.ONE, new BigDecimal("8500"), null);
        var sale = Sale.record("VTE-0043", header, List.of(line), SaleDiscount.NONE.plusOffered(List.of(line)));

        // Act
        sut.post(sale, "Boutique");

        // Assert
        verify(stockMovementService).recordAll(movements.capture());
        assertThat(movements.getValue().getFirst().quantity()).isEqualByComparingTo("-3");
        verify(journalService)
                .record(
                        eq(JournalAction.CREATE),
                        eq("SALE"),
                        eq(sale.getId()),
                        eq("Vente VTE-0043 · Boutique · 1 article(s) · 17 000 Ar · Espèces · 1 offert(s)"));
    }

    @Test
    void post_twoLines_takesTheStockOutOfTheChannelLocationTracesAndPublishes() {
        // Arrange
        var header = new SaleHeader(
                UUID.randomUUID(),
                LocalDate.of(2026, 11, 8),
                UUID.randomUUID(),
                STORE,
                UUID.randomUUID(),
                PaymentMethod.MVOLA);
        var lines = List.of(
                new PricedSaleLine(SOAP, new BigDecimal("3"), new BigDecimal("8500"), null),
                new PricedSaleLine(OIL, new BigDecimal("1"), new BigDecimal("12000"), null));
        var sale = Sale.record("VTE-0042", header, lines);

        // Act
        sut.post(sale, "Boutique");

        // Assert
        verify(stockMovementService).recordAll(movements.capture());
        assertThat(movements.getValue())
                .extracting(StockMovementCommand::articleId, StockMovementCommand::type)
                .containsExactly(tuple(SOAP, StockMovementType.SALE), tuple(OIL, StockMovementType.SALE));
        assertThat(movements.getValue())
                .extracting(StockMovementCommand::locationId)
                .containsOnly(STORE);
        assertThat(movements.getValue().getFirst().quantity()).isEqualByComparingTo("-3");
        verify(journalService)
                .record(
                        eq(JournalAction.CREATE),
                        eq("SALE"),
                        eq(sale.getId()),
                        eq("Vente VTE-0042 · Boutique · 2 article(s) · 37 500 Ar · MVola"));
        verify(events).publishEvent(new SaleRecordedEvent(sale.getId(), "VTE-0042"));
        verifyNoInteractions(promotionService);
    }

    @Test
    void unpost_twoLines_putsTheStockBackInTheLocationTracesAndPublishes() {
        // Arrange
        var header = new SaleHeader(
                UUID.randomUUID(),
                LocalDate.of(2026, 11, 8),
                UUID.randomUUID(),
                STORE,
                UUID.randomUUID(),
                PaymentMethod.ON_DELIVERY);
        var lines = List.of(
                new PricedSaleLine(SOAP, new BigDecimal("3"), new BigDecimal("8500"), null),
                new PricedSaleLine(OIL, new BigDecimal("1"), new BigDecimal("12000"), null));
        var sale = Sale.record("VTE-0042", header, lines);

        // Act
        sut.unpost(sale, "annulation de la livraison LIV-0007");

        // Assert
        verify(stockMovementService).recordAll(movements.capture());
        assertThat(movements.getValue())
                .extracting(StockMovementCommand::articleId, StockMovementCommand::type)
                .containsExactly(tuple(SOAP, StockMovementType.RETURN), tuple(OIL, StockMovementType.RETURN));
        assertThat(movements.getValue())
                .extracting(StockMovementCommand::locationId)
                .containsOnly(STORE);
        assertThat(movements.getValue().getFirst().quantity()).isEqualByComparingTo("3");
        verify(journalService)
                .record(
                        eq(JournalAction.CANCEL),
                        eq("SALE"),
                        eq(sale.getId()),
                        eq("Annulation de la vente VTE-0042 : annulation de la livraison LIV-0007"));
        verify(events).publishEvent(new SaleCancelledEvent(sale.getId(), "VTE-0042"));
    }

    @Test
    void post_saleWithPromotion_countsOneUseOfThePromotion() {
        // Arrange
        var promotionId = UUID.randomUUID();
        var sale = saleWithPromotion(promotionId);

        // Act
        sut.post(sale, "Boutique");

        // Assert
        verify(promotionService).recordUsage(promotionId);
    }

    @Test
    void postAgreed_saleWithPromotion_countsTheUseWithoutCheckingTheLimit() {
        // Arrange
        var promotionId = UUID.randomUUID();
        var sale = saleWithPromotion(promotionId);

        // Act
        sut.postAgreed(sale, "Livraison");

        // Assert
        verify(promotionService).recordAgreedUsage(promotionId);
        verify(promotionService, never()).recordUsage(any());
    }

    @Test
    void unpost_saleWithPromotion_givesTheUseBack() {
        // Arrange
        var promotionId = UUID.randomUUID();
        var sale = saleWithPromotion(promotionId);

        // Act
        sut.unpost(sale, "erreur de saisie");

        // Assert
        verify(promotionService).releaseUsage(promotionId);
        verify(events).publishEvent(new SaleCancelledEvent(sale.getId(), "VTE-0042"));
    }

    @Test
    void unpost_saleReversedAfterItsDay_putsTheStockBackAndJournalsAReversal() {
        // Arrange
        var promotionId = UUID.randomUUID();
        var sale = saleWithPromotion(promotionId);
        sale.reverse(LocalDate.of(2026, 11, 9));

        // Act
        sut.unpost(sale, "avoir AV-2026-0007 : retour client");

        // Assert
        verify(stockMovementService).recordAll(movements.capture());
        assertThat(movements.getValue())
                .extracting(StockMovementCommand::type)
                .containsExactly(StockMovementType.RETURN);
        verify(promotionService).releaseUsage(promotionId);
        verify(journalService)
                .record(
                        eq(JournalAction.REVERSE),
                        eq("SALE"),
                        eq(sale.getId()),
                        eq("Contre-passation de la vente VTE-0042 : avoir AV-2026-0007 : retour client"));
        verify(events).publishEvent(new SaleCancelledEvent(sale.getId(), "VTE-0042"));
    }

    @Test
    void unpost_saleWithoutPromotion_doesNotTouchAnyPromotion() {
        // Arrange
        var sale = saleWithPromotion(null);

        // Act
        sut.unpost(sale, "erreur de saisie");

        // Assert
        verifyNoInteractions(promotionService);
    }

    @Test
    void post_articleBeingCounted_refusesBeforeAnyMovement() {
        // Arrange
        var sale = saleWithPromotion(null);
        doThrow(new ConflictException("Inventaire en cours"))
                .when(inventoryHoldService)
                .requireNotBeingCounted(STORE, List.of(SOAP));

        // Act + Assert
        assertThatThrownBy(() -> sut.post(sale, "Boutique")).isInstanceOf(ConflictException.class);
        verifyNoInteractions(stockMovementService, journalService, events);
    }

    @Test
    void unpost_articleBeingCounted_refusesBeforeAnyMovement() {
        // Arrange
        var sale = saleWithPromotion(null);
        doThrow(new ConflictException("Inventaire en cours"))
                .when(inventoryHoldService)
                .requireNotBeingCounted(STORE, List.of(SOAP));

        // Act + Assert
        assertThatThrownBy(() -> sut.unpost(sale, "retour client")).isInstanceOf(ConflictException.class);
        verifyNoInteractions(stockMovementService, journalService, events);
    }

    @Test
    void traceDifference_displayedLessThanRecorded_saysWhatIsMissingAndWhen() {
        // Arrange : 3 savons à 8 500 Ar ; la caisse en affichait 21 675, le 27/12 à 17:00 à la boutique
        var sale = saleWithPromotion(null);

        // Act
        sut.traceDifference(sale, replay("21675"));

        // Assert
        var text = ArgumentCaptor.forClass(String.class);
        verify(journalService).record(eq(JournalAction.UPDATE), eq("SALE"), eq(sale.getId()), text.capture());
        assertThat(text.getValue().replaceAll("[\\u00A0\\u202F]", " "))
                .isEqualTo("Vente VTE-0042 faite sans réseau le 27/12/2026 à 17:00 : 21 675 Ar affichés à la caisse, "
                        + "25 500 Ar enregistrés, 3 825 Ar d'écart");
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"25500", "25500.40"})
    void traceDifference_sameAmountRoundingOrUnknown_tracesNothing(String displayed) {
        // Act
        sut.traceDifference(saleWithPromotion(null), replay(displayed));

        // Assert
        verifyNoInteractions(journalService);
    }

    private static SaleReplay replay(String displayed) {
        var total = displayed == null ? null : new BigDecimal(displayed);
        return new SaleReplay(Instant.parse("2026-12-27T14:00:00Z"), total);
    }

    private static Sale saleWithPromotion(UUID promotionId) {
        var header = new SaleHeader(
                UUID.randomUUID(),
                LocalDate.of(2026, 11, 8),
                UUID.randomUUID(),
                STORE,
                UUID.randomUUID(),
                PaymentMethod.CASH);
        var lines = List.of(new PricedSaleLine(SOAP, new BigDecimal("3"), new BigDecimal("8500"), null));
        var discount = promotionId == null ? SaleDiscount.NONE : new SaleDiscount(promotionId, new BigDecimal("3825"));
        return Sale.record("VTE-0042", header, lines, discount);
    }
}
