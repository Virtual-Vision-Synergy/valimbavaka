package org.vvs.valimbavaka.feature.sale.service.impl;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.AdditionalAnswers.returnsFirstArg;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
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
import org.vvs.valimbavaka.feature.article.service.ArticleService;
import org.vvs.valimbavaka.feature.day.domain.DayStatus;
import org.vvs.valimbavaka.feature.day.dto.BusinessDayRDto;
import org.vvs.valimbavaka.feature.day.service.BusinessDayService;
import org.vvs.valimbavaka.feature.sale.domain.PaymentMethod;
import org.vvs.valimbavaka.feature.sale.domain.PricedSaleLine;
import org.vvs.valimbavaka.feature.sale.domain.Sale;
import org.vvs.valimbavaka.feature.sale.domain.SaleCommand;
import org.vvs.valimbavaka.feature.sale.domain.SaleDiscount;
import org.vvs.valimbavaka.feature.sale.domain.SaleHeader;
import org.vvs.valimbavaka.feature.sale.domain.SaleReplay;
import org.vvs.valimbavaka.feature.sale.dto.SaleChannelOptionRDto;
import org.vvs.valimbavaka.feature.sale.dto.SaleLineWDto;
import org.vvs.valimbavaka.feature.sale.dto.SaleWDto;
import org.vvs.valimbavaka.feature.sale.mapper.SaleMapper;
import org.vvs.valimbavaka.feature.sale.repository.SaleRepository;
import org.vvs.valimbavaka.feature.stock.service.SupplierReceiptService;
import org.vvs.valimbavaka.shared.operation.OperationStatus;

@ExtendWith(MockitoExtension.class)
class SaleServiceImplTest {

    private static final LocalDate TODAY = LocalDate.of(2026, 11, 8);
    private static final UUID DAY = UUID.randomUUID();
    private static final UUID CHANNEL = UUID.randomUUID();
    private static final UUID STORE = UUID.randomUUID();
    private static final UUID SELLER = UUID.randomUUID();
    private static final UUID SOAP = UUID.randomUUID();
    private static final UUID SALE_ID = UUID.randomUUID();

    @Mock
    private SaleRepository saleRepository;

    @Mock
    private SaleMapper saleMapper;

    @Mock
    private BusinessDayService businessDayService;

    @Mock
    private SalePolicy policy;

    @Mock
    private SaleLedger ledger;

    @Mock
    private SaleFormAssembler formAssembler;

    @Mock
    private SaleDiscounts discounts;

    @Mock
    private ArticleService articleService;

    @Mock
    private SupplierReceiptService supplierReceiptService;

    private SaleServiceImpl sut;

    @BeforeEach
    void setUp() {
        var costs = new SaleCosts(articleService, supplierReceiptService);
        sut = new SaleServiceImpl(
                saleRepository, saleMapper, businessDayService, policy, ledger, formAssembler, discounts, costs);
    }

    @Test
    void createSale_openDay_recordsTheSaleInTheDayAndTakesTheStockOfTheChannelLocation() {
        // Arrange
        when(businessDayService.requireOpenDay()).thenReturn(openDay());
        var line = new PricedSaleLine(SOAP, new BigDecimal("2"), new BigDecimal("8500"), null);
        var channel = new SaleChannelOptionRDto(CHANNEL, "FACEBOOK", "Facebook", STORE);
        when(policy.check(any())).thenReturn(new CheckedSale(channel, List.of(line)));
        when(discounts.of(any(), any())).thenReturn(SaleDiscount.NONE);
        when(saleRepository.nextNumber()).thenReturn(42L);
        when(saleRepository.save(any(Sale.class))).then(returnsFirstArg());
        var lines = List.of(new SaleLineWDto(SOAP, new BigDecimal("2"), null));
        var request = new SaleWDto(CHANNEL, SELLER, PaymentMethod.CARD, lines, null, null);

        // Act
        sut.createSale(request, null, null);

        // Assert
        var commands = ArgumentCaptor.forClass(SaleCommand.class);
        verify(policy).check(commands.capture());
        assertThat(commands.getValue().lines().getFirst().unitPrice()).isNull();
        var sales = ArgumentCaptor.forClass(Sale.class);
        verify(ledger).post(sales.capture(), eq("Facebook"));
        var sale = sales.getValue();
        assertThat(sale.getNumber()).isEqualTo("VTE-0042");
        assertThat(sale.getBusinessDayId()).isEqualTo(DAY);
        assertThat(sale.getBusinessDate()).isEqualTo(TODAY);
        assertThat(sale.getStockLocationId()).isEqualTo(STORE);
        assertThat(sale.getSellerId()).isEqualTo(SELLER);
        assertThat(sale.getPaymentMethod()).isEqualTo(PaymentMethod.CARD);
        assertThat(sale.getTotal()).isEqualByComparingTo("17000");
    }

    @Test
    void createSale_newRequestKey_isKeptWithTheSale() {
        // Arrange
        var key = UUID.randomUUID();
        when(saleRepository.findByRequestKey(key)).thenReturn(Optional.empty());
        when(businessDayService.requireOpenDay()).thenReturn(openDay());
        var line = new PricedSaleLine(SOAP, BigDecimal.ONE, new BigDecimal("8500"), new BigDecimal("4000"));
        var channel = new SaleChannelOptionRDto(CHANNEL, "STORE", "Boutique", STORE);
        when(policy.check(any())).thenReturn(new CheckedSale(channel, List.of(line)));
        when(discounts.of(any(), any())).thenReturn(SaleDiscount.NONE);
        when(saleRepository.save(any(Sale.class))).then(returnsFirstArg());
        var lines = List.of(new SaleLineWDto(SOAP, BigDecimal.ONE, null));

        // Act
        sut.createSale(new SaleWDto(CHANNEL, SELLER, PaymentMethod.CASH, lines, null, null), key, null);

        // Assert
        var sales = ArgumentCaptor.forClass(Sale.class);
        verify(ledger).post(sales.capture(), eq("Boutique"));
        assertThat(sales.getValue().getRequestKey()).isEqualTo(key);
    }

    @Test
    void createSale_requestKeyAlreadyRecorded_returnsTheFirstSaleWithoutSellingAgain() {
        // Arrange : la journée de la première vente est close et celle du jour n'est pas ouverte
        var key = UUID.randomUUID();
        var first = validatedSale(DAY);
        when(saleRepository.findByRequestKey(key)).thenReturn(Optional.of(first));
        var lines = List.of(new SaleLineWDto(SOAP, BigDecimal.ONE, null));

        // Act
        sut.createSale(new SaleWDto(CHANNEL, SELLER, PaymentMethod.CASH, lines, null, null), key, null);

        // Assert
        verify(saleMapper).toRDto(first);
        verifyNoInteractions(businessDayService, policy, ledger);
        verify(saleRepository, never()).save(any());
    }

    @Test
    void createSale_offeredQuantity_isHandedToThePolicyWithTheLine() {
        // Arrange
        when(businessDayService.requireOpenDay()).thenReturn(openDay());
        when(policy.check(any())).thenThrow(new BusinessException("refus"));
        var lines = List.of(new SaleLineWDto(SOAP, new BigDecimal("3"), BigDecimal.ONE));
        var request = new SaleWDto(CHANNEL, SELLER, PaymentMethod.CASH, lines, null, null);

        // Act
        assertThatThrownBy(() -> sut.createSale(request, null, null)).isInstanceOf(BusinessException.class);

        // Assert
        var commands = ArgumentCaptor.forClass(SaleCommand.class);
        verify(policy).check(commands.capture());
        assertThat(commands.getValue().lines().getFirst().offered()).isEqualByComparingTo("1");
    }

    @Test
    void createSale_articleWithoutCost_freezesTheCostOfItsLastReceipt() {
        // Arrange
        when(businessDayService.requireOpenDay()).thenReturn(openDay());
        var line = new PricedSaleLine(SOAP, BigDecimal.ONE, new BigDecimal("35000"), null);
        var channel = new SaleChannelOptionRDto(CHANNEL, "STORE", "Boutique", STORE);
        when(policy.check(any())).thenReturn(new CheckedSale(channel, List.of(line)));
        when(supplierReceiptService.getLastUnitCosts(List.of(SOAP)))
                .thenReturn(Map.of(SOAP, new BigDecimal("14000.00")));
        when(discounts.of(any(), any())).thenReturn(SaleDiscount.NONE);
        when(saleRepository.nextNumber()).thenReturn(45L);
        when(saleRepository.save(any(Sale.class))).then(returnsFirstArg());
        var lines = List.of(new SaleLineWDto(SOAP, BigDecimal.ONE, null));

        // Act
        sut.createSale(new SaleWDto(CHANNEL, SELLER, PaymentMethod.CASH, lines, null, null), null, null);

        // Assert
        var sales = ArgumentCaptor.forClass(Sale.class);
        verify(ledger).post(sales.capture(), eq("Boutique"));
        assertThat(sales.getValue().getLines().getFirst().getUnitCost()).isEqualByComparingTo("14000");
    }

    @Test
    void createSale_madeOffline_isCountedPastTheLimitAndItsDifferenceIsTraced() {
        // Arrange : 8 000 Ar affichés sans réseau, 8 500 Ar au serveur
        var enteredAt = Instant.parse("2026-12-28T07:15:00Z");
        when(businessDayService.requireOpenDay()).thenReturn(openDay());
        var line = new PricedSaleLine(SOAP, BigDecimal.ONE, new BigDecimal("8500"), null);
        var channel = new SaleChannelOptionRDto(CHANNEL, "STORE", "Boutique", STORE);
        when(policy.check(any())).thenReturn(new CheckedSale(channel, List.of(line)));
        when(discounts.of(any(), any())).thenReturn(SaleDiscount.NONE);
        when(saleRepository.nextNumber()).thenReturn(46L);
        when(saleRepository.save(any(Sale.class))).then(returnsFirstArg());
        var lines = List.of(new SaleLineWDto(SOAP, BigDecimal.ONE, null));
        var displayed = new BigDecimal("8000");
        var request = new SaleWDto(CHANNEL, SELLER, PaymentMethod.CASH, lines, null, null, null, displayed);

        // Act
        sut.createSale(request, null, enteredAt);

        // Assert
        verify(ledger).postAgreed(any(Sale.class), eq("Boutique"));
        verify(ledger).traceDifference(any(Sale.class), eq(new SaleReplay(enteredAt, displayed)));
        verify(ledger, never()).post(any(), any());
    }

    @Test
    void createSale_promoCode_isHandedToTheDiscountDecisionAndABlankCodeIsDropped() {
        // Arrange
        when(businessDayService.requireOpenDay()).thenReturn(openDay());
        var line = new PricedSaleLine(SOAP, new BigDecimal("2"), new BigDecimal("8500"), null);
        var channel = new SaleChannelOptionRDto(CHANNEL, "STORE", "Boutique", STORE);
        when(policy.check(any())).thenReturn(new CheckedSale(channel, List.of(line)));
        when(discounts.of(any(), any())).thenReturn(SaleDiscount.NONE);
        when(saleRepository.nextNumber()).thenReturn(44L);
        when(saleRepository.save(any(Sale.class))).then(returnsFirstArg());
        var lines = List.of(new SaleLineWDto(SOAP, new BigDecimal("2"), null));

        // Act
        sut.createSale(new SaleWDto(CHANNEL, SELLER, PaymentMethod.CASH, lines, " octo20 ", null), null, null);
        sut.createSale(new SaleWDto(CHANNEL, SELLER, PaymentMethod.CASH, lines, "   ", null), null, null);

        // Assert
        var commands = ArgumentCaptor.forClass(SaleCommand.class);
        verify(discounts, times(2)).of(commands.capture(), any());
        assertThat(commands.getAllValues()).extracting(SaleCommand::promoCode).containsExactly(" octo20 ", null);
    }

    @Test
    void createSale_automaticPromotion_recordsTheDiscountAndThePromotionDecidedByTheServer() {
        // Arrange
        when(businessDayService.requireOpenDay()).thenReturn(openDay());
        var line = new PricedSaleLine(SOAP, new BigDecimal("2"), new BigDecimal("8500"), null);
        var channel = new SaleChannelOptionRDto(CHANNEL, "STORE", "Boutique", STORE);
        when(policy.check(any())).thenReturn(new CheckedSale(channel, List.of(line)));
        var promotionId = UUID.randomUUID();
        when(discounts.of(any(), eq(List.of(line)))).thenReturn(new SaleDiscount(promotionId, new BigDecimal("2550")));
        when(saleRepository.nextNumber()).thenReturn(43L);
        when(saleRepository.save(any(Sale.class))).then(returnsFirstArg());
        var lines = List.of(new SaleLineWDto(SOAP, new BigDecimal("2"), null));

        // Act
        sut.createSale(new SaleWDto(CHANNEL, SELLER, PaymentMethod.CASH, lines, null, null), null, null);

        // Assert
        var sales = ArgumentCaptor.forClass(Sale.class);
        verify(ledger).post(sales.capture(), eq("Boutique"));
        var sale = sales.getValue();
        assertThat(sale.getSubtotal()).isEqualByComparingTo("17000");
        assertThat(sale.getDiscountAmount()).isEqualByComparingTo("2550");
        assertThat(sale.getPromotionId()).isEqualTo(promotionId);
        assertThat(sale.getTotal()).isEqualByComparingTo("14450");
    }

    @Test
    void record_dayNotOpened_throwsConflictAndRecordsNothing() {
        // Arrange
        var closed = new ConflictException("La journée du 08/11/2026 n'est pas ouverte.");
        when(businessDayService.requireOpenDay()).thenThrow(closed);
        var command = new SaleCommand(CHANNEL, SELLER, PaymentMethod.CASH, List.of());

        // Act + Assert
        assertThatThrownBy(() -> sut.record(command)).isInstanceOf(ConflictException.class);
        verifyNoInteractions(policy, saleRepository, ledger);
    }

    @Test
    void cancel_saleOfTheOpenDay_cancelsItAndPutsTheStockBack() {
        // Arrange
        var sale = validatedSale(DAY);
        when(saleRepository.findById(SALE_ID)).thenReturn(Optional.of(sale));
        when(businessDayService.requireOpenDay()).thenReturn(openDay());

        // Act
        sut.cancel(SALE_ID, " erreur de saisie ");

        // Assert
        assertThat(sale.getStatus()).isEqualTo(OperationStatus.CANCELLED);
        verify(ledger).unpost(sale, "erreur de saisie");
    }

    @Test
    void cancel_saleOfAClosedDay_throwsConflictAndKeepsTheSale() {
        // Arrange
        var sale = validatedSale(UUID.randomUUID());
        when(saleRepository.findById(SALE_ID)).thenReturn(Optional.of(sale));
        when(businessDayService.requireOpenDay()).thenReturn(openDay());

        // Act + Assert
        assertThatThrownBy(() -> sut.cancel(SALE_ID, "erreur")).isInstanceOf(ConflictException.class);
        assertThat(sale.getStatus()).isEqualTo(OperationStatus.VALIDATED);
        verifyNoInteractions(ledger);
    }

    @Test
    void cancel_alreadyCancelledSale_throwsConflictAndMovesNoStock() {
        // Arrange
        var sale = validatedSale(DAY);
        sale.cancel();
        when(saleRepository.findById(SALE_ID)).thenReturn(Optional.of(sale));
        when(businessDayService.requireOpenDay()).thenReturn(openDay());

        // Act + Assert
        assertThatThrownBy(() -> sut.cancel(SALE_ID, "erreur")).isInstanceOf(ConflictException.class);
        verifyNoInteractions(ledger);
    }

    @Test
    void cancel_unknownSale_throwsNotFound() {
        // Arrange
        when(saleRepository.findById(SALE_ID)).thenReturn(Optional.empty());

        // Act + Assert
        assertThatThrownBy(() -> sut.cancel(SALE_ID, "erreur")).isInstanceOf(NotFoundException.class);
    }

    @Test
    void reverse_saleOfTheOpenDay_cancelsItLikeAHotCancellation() {
        // Arrange
        var sale = validatedSale(DAY);
        when(saleRepository.findById(SALE_ID)).thenReturn(Optional.of(sale));
        when(businessDayService.requireOpenDay()).thenReturn(openDay());

        // Act
        sut.reverse(SALE_ID, " retour client ");

        // Assert
        assertThat(sale.getStatus()).isEqualTo(OperationStatus.CANCELLED);
        assertThat(sale.getReversedOn()).isNull();
        verify(ledger).unpost(sale, "retour client");
    }

    @Test
    void reverse_saleOfAnEarlierDay_reversesItAtTheDateOfTheOpenDay() {
        // Arrange
        var sale = validatedSale(UUID.randomUUID(), TODAY.minusDays(1));
        when(saleRepository.findById(SALE_ID)).thenReturn(Optional.of(sale));
        when(businessDayService.requireOpenDay()).thenReturn(openDay());

        // Act
        sut.reverse(SALE_ID, " retour client ");

        // Assert
        assertThat(sale.getStatus()).isEqualTo(OperationStatus.REVERSED);
        assertThat(sale.getReversedOn()).isEqualTo(TODAY);
        assertThat(sale.getBusinessDate()).isEqualTo(TODAY.minusDays(1));
        verify(ledger).unpost(sale, "retour client");
    }

    @Test
    void reverse_noOpenDay_throwsConflictAndKeepsTheSale() {
        // Arrange
        var sale = validatedSale(UUID.randomUUID(), TODAY.minusDays(1));
        when(saleRepository.findById(SALE_ID)).thenReturn(Optional.of(sale));
        when(businessDayService.requireOpenDay()).thenThrow(new ConflictException("La journée n'est pas ouverte."));

        // Act + Assert
        assertThatThrownBy(() -> sut.reverse(SALE_ID, "retour")).isInstanceOf(ConflictException.class);
        assertThat(sale.getStatus()).isEqualTo(OperationStatus.VALIDATED);
        verifyNoInteractions(ledger);
    }

    @Test
    void reverse_alreadyReversedSale_throwsConflictAndMovesNoStock() {
        // Arrange
        var sale = validatedSale(UUID.randomUUID(), TODAY.minusDays(1));
        sale.reverse(TODAY);
        when(saleRepository.findById(SALE_ID)).thenReturn(Optional.of(sale));
        when(businessDayService.requireOpenDay()).thenReturn(openDay());

        // Act + Assert
        assertThatThrownBy(() -> sut.reverse(SALE_ID, "retour")).isInstanceOf(ConflictException.class);
        verifyNoInteractions(ledger);
    }

    @Test
    void reverse_unknownSale_throwsNotFound() {
        // Arrange
        when(saleRepository.findById(SALE_ID)).thenReturn(Optional.empty());

        // Act + Assert
        assertThatThrownBy(() -> sut.reverse(SALE_ID, "retour")).isInstanceOf(NotFoundException.class);
    }

    private static Sale validatedSale(UUID businessDayId) {
        return validatedSale(businessDayId, TODAY);
    }

    private static Sale validatedSale(UUID businessDayId, LocalDate date) {
        var header = new SaleHeader(businessDayId, date, CHANNEL, STORE, SELLER, PaymentMethod.ON_DELIVERY);
        var line = new PricedSaleLine(SOAP, new BigDecimal("1"), new BigDecimal("8500"), null);
        return Sale.record("VTE-0042", header, List.of(line));
    }

    private static BusinessDayRDto openDay() {
        return new BusinessDayRDto(DAY, TODAY, DayStatus.OPEN, List.of(), Instant.EPOCH, null);
    }
}
