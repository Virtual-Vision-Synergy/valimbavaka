package org.vvs.valimbavaka.feature.stock.service.impl;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import org.vvs.valimbavaka.core.exception.BusinessException;
import org.vvs.valimbavaka.core.exception.ConflictException;
import org.vvs.valimbavaka.core.exception.NotFoundException;
import org.vvs.valimbavaka.feature.article.domain.ArticleType;
import org.vvs.valimbavaka.feature.article.domain.ArticleUnit;
import org.vvs.valimbavaka.feature.article.dto.ArticleRDto;
import org.vvs.valimbavaka.feature.article.service.ArticleService;
import org.vvs.valimbavaka.feature.journal.domain.JournalAction;
import org.vvs.valimbavaka.feature.journal.service.JournalService;
import org.vvs.valimbavaka.feature.stock.domain.StockMovementCommand;
import org.vvs.valimbavaka.feature.stock.domain.StockMovementType;
import org.vvs.valimbavaka.feature.stock.domain.SupplierReceipt;
import org.vvs.valimbavaka.feature.stock.domain.SupplierReceiptCommand;
import org.vvs.valimbavaka.feature.stock.domain.SupplierReceiptLineCommand;
import org.vvs.valimbavaka.feature.stock.dto.SupplierReceiptCorrectionWDto;
import org.vvs.valimbavaka.feature.stock.mapper.SupplierReceiptMapper;
import org.vvs.valimbavaka.feature.stock.repository.SupplierReceiptRepository;
import org.vvs.valimbavaka.feature.stock.service.CountedStockGuard;
import org.vvs.valimbavaka.feature.stock.service.RestockOrderService;
import org.vvs.valimbavaka.feature.stock.service.StockMovementService;

@ExtendWith(MockitoExtension.class)
class SupplierReceiptCorrectionServiceImplTest {

    private static final UUID RECEIPT_ID = UUID.randomUUID();
    private static final UUID SOAP_ID = UUID.randomUUID();
    private static final UUID WAREHOUSE_ID = UUID.randomUUID();
    private static final UUID STORE_ID = UUID.randomUUID();

    @Mock
    private CountedStockGuard countedStockGuard;

    @Mock
    private SupplierReceiptRepository supplierReceiptRepository;

    @Mock
    private ArticleService articleService;

    @Mock
    private RestockOrderService restockOrderService;

    @Mock
    private StockMovementService stockMovementService;

    @Mock
    private JournalService journalService;

    private SupplierReceipt receipt;
    private SupplierReceiptCorrectionServiceImpl sut;

    @BeforeEach
    void setUp() {
        sut = new SupplierReceiptCorrectionServiceImpl(
                supplierReceiptRepository,
                articleService,
                stockMovementService,
                countedStockGuard,
                new ReceiptViews(new SupplierReceiptMapper(), articleService, restockOrderService),
                journalService);
        var line = new SupplierReceiptLineCommand(
                SOAP_ID, "ART-0001", "Savon noir 100 g", new BigDecimal("100"), new BigDecimal("3000"));
        receipt = SupplierReceipt.create(
                "REC-000003",
                new SupplierReceiptCommand(UUID.randomUUID(), "Huiles Ravo", WAREHOUSE_ID, null, null, List.of(line)));
        ReflectionTestUtils.setField(receipt, "id", RECEIPT_ID);
        lenient().when(supplierReceiptRepository.findById(RECEIPT_ID)).thenReturn(Optional.of(receipt));
        lenient().when(supplierReceiptRepository.save(receipt)).thenReturn(receipt);
        lenient().when(articleService.getArticleById(SOAP_ID)).thenReturn(soap());
    }

    @Test
    void correct_quantityInAStoreAlreadyCounted_isRefusedAndMovesNothing() {
        // Arrange
        doThrow(new ConflictException("La journée est clôturée"))
                .when(countedStockGuard)
                .requireStillOpen(any(), anyString());

        // Act + Assert
        assertThatThrownBy(() -> sut.correct(RECEIPT_ID, correction("10", "3000", STORE_ID)))
                .isInstanceOf(ConflictException.class);
        verifyNoInteractions(stockMovementService);
    }

    @Test
    void correct_costOnly_isAllowedWhateverTheDay() {
        // Act
        sut.correct(RECEIPT_ID, correction("100", "3200", null));

        // Assert
        verifyNoInteractions(countedStockGuard, stockMovementService);
    }

    @Test
    void correct_quantity100To10_movesOnlyTheDifferenceFromTheReceiptLocation() {
        // Act
        var result = sut.correct(RECEIPT_ID, correction("10", "3000", null));

        // Assert
        assertThat(result.lines().getFirst().quantity()).isEqualByComparingTo("10");
        verify(stockMovementService)
                .record(new StockMovementCommand(
                        SOAP_ID, WAREHOUSE_ID, StockMovementType.RECEIPT, new BigDecimal("-90"), RECEIPT_ID));
        verify(journalService)
                .record(
                        JournalAction.UPDATE,
                        "SUPPLIER_RECEIPT",
                        RECEIPT_ID,
                        "Correction de la réception REC-000003, ART-0001, quantité 100 → 10 : erreur de saisie");
    }

    @Test
    void correct_otherLocation_movesTheDifferenceThere() {
        // Act
        sut.correct(RECEIPT_ID, correction("110", "3000", STORE_ID));

        // Assert
        verify(stockMovementService)
                .record(new StockMovementCommand(
                        SOAP_ID, STORE_ID, StockMovementType.RECEIPT, new BigDecimal("10"), RECEIPT_ID));
    }

    @Test
    void correct_costOnly_movesNothingAndTracesTheCost() {
        // Act
        var result = sut.correct(RECEIPT_ID, correction("100", "3200", null));

        // Assert
        assertThat(result.totalCost()).isEqualByComparingTo("320000");
        verifyNoInteractions(stockMovementService);
        verify(journalService)
                .record(
                        JournalAction.UPDATE,
                        "SUPPLIER_RECEIPT",
                        RECEIPT_ID,
                        "Correction de la réception REC-000003, ART-0001, coût 3 000 → 3 200 Ar : erreur de saisie");
    }

    @Test
    void correct_sameValues_throwsBusinessExceptionAndTracesNothing() {
        assertThatThrownBy(() -> sut.correct(RECEIPT_ID, correction("100.000", "3000.00", null)))
                .isInstanceOf(BusinessException.class);
        verifyNoInteractions(stockMovementService, journalService);
    }

    @Test
    void correct_fractionOfAPiece_throwsBusinessExceptionAndMovesNothing() {
        assertThatThrownBy(() -> sut.correct(RECEIPT_ID, correction("10.5", "3000", null)))
                .isInstanceOf(BusinessException.class);
        verifyNoInteractions(stockMovementService, journalService);
    }

    @Test
    void correct_unitsNoLongerThere_propagatesTheConflictAndTracesNothing() {
        // Arrange
        when(stockMovementService.record(any())).thenThrow(new ConflictException("Stock insuffisant"));

        // Act + Assert
        assertThatThrownBy(() -> sut.correct(RECEIPT_ID, correction("10", "3000", null)))
                .isInstanceOf(ConflictException.class);
        verify(supplierReceiptRepository, never()).save(any());
        verifyNoInteractions(journalService);
    }

    @Test
    void correct_reversedReceipt_throwsConflict() {
        // Arrange
        receipt.reverse();

        // Act + Assert
        assertThatThrownBy(() -> sut.correct(RECEIPT_ID, correction("10", "3000", null)))
                .isInstanceOf(ConflictException.class);
        verifyNoInteractions(stockMovementService, journalService);
    }

    @Test
    void correct_articleNotInTheReceipt_throwsNotFound() {
        // Arrange
        var request = new SupplierReceiptCorrectionWDto(
                UUID.randomUUID(), BigDecimal.ONE, BigDecimal.ONE, null, "erreur de saisie");

        // Act + Assert
        assertThatThrownBy(() -> sut.correct(RECEIPT_ID, request)).isInstanceOf(NotFoundException.class);
    }

    private static SupplierReceiptCorrectionWDto correction(String quantity, String cost, @Nullable UUID locationId) {
        return new SupplierReceiptCorrectionWDto(
                SOAP_ID, new BigDecimal(quantity), new BigDecimal(cost), locationId, " erreur de saisie ");
    }

    private static ArticleRDto soap() {
        var now = Instant.parse("2026-11-08T08:00:00Z");
        return new ArticleRDto(
                SOAP_ID,
                "ART-0001",
                "Savon noir 100 g",
                null,
                ArticleType.FINISHED,
                null,
                ArticleUnit.PIECE,
                new BigDecimal("3000"),
                null,
                BigDecimal.TEN,
                null,
                true,
                now,
                now,
                0);
    }
}
