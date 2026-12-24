package org.vvs.valimbavaka.feature.delivery.service.impl;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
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
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.vvs.valimbavaka.core.exception.BusinessException;
import org.vvs.valimbavaka.core.exception.ConflictException;
import org.vvs.valimbavaka.feature.delivery.domain.DeliveryCustomer;
import org.vvs.valimbavaka.feature.delivery.domain.DeliveryFailure;
import org.vvs.valimbavaka.feature.delivery.domain.DeliveryFailureReason;
import org.vvs.valimbavaka.feature.delivery.domain.DeliveryGoodsReturn;
import org.vvs.valimbavaka.feature.delivery.domain.DeliveryGoodsReturn.Extent;
import org.vvs.valimbavaka.feature.delivery.domain.DeliveryOrder;
import org.vvs.valimbavaka.feature.delivery.domain.DeliveryOrderCommand;
import org.vvs.valimbavaka.feature.delivery.domain.DeliveryOrderLineCommand;
import org.vvs.valimbavaka.feature.referential.service.ReferentialService;
import org.vvs.valimbavaka.feature.stock.service.StockService;
import org.vvs.valimbavaka.feature.transfer.domain.TransferCommand;
import org.vvs.valimbavaka.feature.transfer.domain.TransferLineCommand;
import org.vvs.valimbavaka.feature.transfer.domain.TransferOrigin;
import org.vvs.valimbavaka.feature.transfer.domain.TransferStatus;
import org.vvs.valimbavaka.feature.transfer.dto.TransferLineRDto;
import org.vvs.valimbavaka.feature.transfer.dto.TransferRDto;
import org.vvs.valimbavaka.feature.transfer.service.TransferService;

@ExtendWith(MockitoExtension.class)
class DeliveryReturnTest {

    private static final UUID DELIVERY_ID = UUID.randomUUID();
    private static final UUID WAREHOUSE_ID = UUID.randomUUID();
    private static final UUID RETURN_ID = UUID.randomUUID();
    private static final UUID SOAP_ID = UUID.randomUUID();
    private static final UUID OIL_ID = UUID.randomUUID();

    @Mock
    private TransferService transferService;

    @Mock
    private StockService stockService;

    @Mock
    private ReferentialService referentialService;

    private DeliveryReturn sut;

    @BeforeEach
    void setUp() {
        sut = new DeliveryReturn(transferService, stockService, referentialService);
    }

    @Test
    void record_orderWithTwoLines_returnsEveryArticleFromDeliveryToTheWarehouse() {
        // Arrange
        var returnId = UUID.randomUUID();
        when(referentialService.requireActiveStockLocationId("DELIVERY")).thenReturn(DELIVERY_ID);
        when(referentialService.requireActiveStockLocationId("WAREHOUSE")).thenReturn(WAREHOUSE_ID);
        holds(Map.of(SOAP_ID, new BigDecimal("10"), OIL_ID, new BigDecimal("0.500")));
        when(transferService.record(any())).thenReturn(transfer(returnId));

        // Act
        var result = sut.record(order());

        // Assert
        assertThat(result).isEqualTo(new DeliveryGoodsReturn(returnId, Extent.COMPLETE));
        var command = ArgumentCaptor.forClass(TransferCommand.class);
        verify(transferService).record(command.capture());
        assertThat(command.getValue().origin()).isEqualTo(TransferOrigin.RETURN);
        assertThat(command.getValue().fromLocationId()).isEqualTo(DELIVERY_ID);
        assertThat(command.getValue().toLocationId()).isEqualTo(WAREHOUSE_ID);
        assertThat(command.getValue().lines())
                .containsExactly(
                        new TransferLineCommand(SOAP_ID, new BigDecimal("2")),
                        new TransferLineCommand(OIL_ID, new BigDecimal("0.5")));
        assertThat(command.getValue().note()).isEqualTo("Retour de la livraison non aboutie LIV-0042");
    }

    @Test
    void record_deliveryHoldsOnlyAPart_returnsWhatIsThere() {
        // Arrange
        var returnId = UUID.randomUUID();
        when(referentialService.requireActiveStockLocationId("DELIVERY")).thenReturn(DELIVERY_ID);
        when(referentialService.requireActiveStockLocationId("WAREHOUSE")).thenReturn(WAREHOUSE_ID);
        holds(Map.of(SOAP_ID, BigDecimal.ONE));
        when(transferService.record(any())).thenReturn(transfer(returnId));

        // Act
        var result = sut.record(order());

        // Assert
        assertThat(result).isEqualTo(new DeliveryGoodsReturn(returnId, Extent.PARTIAL));
        var command = ArgumentCaptor.forClass(TransferCommand.class);
        verify(transferService).record(command.capture());
        assertThat(command.getValue().lines()).containsExactly(new TransferLineCommand(SOAP_ID, BigDecimal.ONE));
    }

    @Test
    void record_articlesNeverLeft_recordsNoTransferInsteadOfFailing() {
        // Arrange
        when(referentialService.requireActiveStockLocationId("DELIVERY")).thenReturn(DELIVERY_ID);
        holds(Map.of(SOAP_ID, BigDecimal.ZERO));

        // Act
        var result = sut.record(order());

        // Assert
        assertThat(result).isEqualTo(new DeliveryGoodsReturn(null, Extent.NOTHING_HELD));
        verify(transferService, never()).record(any());
    }

    @Test
    void undoReturn_nothingCameBack_movesNothing() {
        // Act
        sut.undoReturn(order());

        // Assert
        verify(transferService, never()).record(any());
    }

    @Test
    void undoReturn_orderWithTwoLines_sendsEveryArticleBackFromTheWarehouseToDelivery() {
        // Arrange
        when(referentialService.requireActiveStockLocationId("DELIVERY")).thenReturn(DELIVERY_ID);
        when(referentialService.requireActiveStockLocationId("WAREHOUSE")).thenReturn(WAREHOUSE_ID);
        when(transferService.record(any())).thenReturn(transfer(UUID.randomUUID()));

        // Act
        sut.undoReturn(failed());

        // Assert
        var command = ArgumentCaptor.forClass(TransferCommand.class);
        verify(transferService).record(command.capture());
        assertThat(command.getValue().origin()).isEqualTo(TransferOrigin.MANUAL);
        assertThat(command.getValue().fromLocationId()).isEqualTo(WAREHOUSE_ID);
        assertThat(command.getValue().toLocationId()).isEqualTo(DELIVERY_ID);
        assertThat(command.getValue().lines())
                .containsExactly(
                        new TransferLineCommand(SOAP_ID, new BigDecimal("2")),
                        new TransferLineCommand(OIL_ID, new BigDecimal("0.5")));
        assertThat(command.getValue().note()).isEqualTo("Annulation du retour de la livraison LIV-0042");
    }

    @Test
    void undoReturn_warehouseLacksTheArticles_propagatesTheConflict() {
        // Arrange
        when(referentialService.requireActiveStockLocationId("DELIVERY")).thenReturn(DELIVERY_ID);
        when(referentialService.requireActiveStockLocationId("WAREHOUSE")).thenReturn(WAREHOUSE_ID);
        when(transferService.record(any())).thenThrow(new ConflictException("Stock insuffisant."));
        var order = failed();

        // Act + Assert
        assertThatThrownBy(() -> sut.undoReturn(order)).isInstanceOf(ConflictException.class);
    }

    @Test
    void record_deliveryLocationInactive_throwsBusinessExceptionAndRecordsNoReturn() {
        // Arrange
        when(referentialService.requireActiveStockLocationId("DELIVERY"))
                .thenThrow(new BusinessException("L'emplacement de stock DELIVERY est inconnu ou inactif."));
        var order = order();

        // Act + Assert
        assertThatThrownBy(() -> sut.record(order)).isInstanceOf(BusinessException.class);
        verify(transferService, never()).record(any());
    }

    private void holds(Map<UUID, BigDecimal> quantities) {
        when(stockService.getQuantities(DELIVERY_ID, List.of(SOAP_ID, OIL_ID))).thenReturn(quantities);
    }

    /** Failed order whose two lines came back with the return {@code RETURN_ID}. */
    private DeliveryOrder failed() {
        var order = order();
        order.fail(new DeliveryFailure(DeliveryFailureReason.ABSENT, null), RETURN_ID);
        when(transferService.getTransfersByIds(List.of(RETURN_ID))).thenReturn(List.of(transfer(RETURN_ID)));
        return order;
    }

    private static DeliveryOrder order() {
        var customer = new DeliveryCustomer("Rakoto Be", "034 12 345 67", "Lot II J 45, rue Pasteur", null);
        var lines = List.of(
                new DeliveryOrderLineCommand(SOAP_ID, new BigDecimal("2"), new BigDecimal("8500.00")),
                new DeliveryOrderLineCommand(OIL_ID, new BigDecimal("0.5"), new BigDecimal("12000.00")));
        var command = new DeliveryOrderCommand(customer, UUID.randomUUID(), LocalDate.of(2026, 11, 9), null, lines);
        return DeliveryOrder.create("LIV-0042", 1, command);
    }

    private static TransferRDto transfer(UUID id) {
        return new TransferRDto(
                id,
                "RET-0007",
                TransferOrigin.RETURN,
                TransferStatus.RETURN,
                DELIVERY_ID,
                WAREHOUSE_ID,
                null,
                List.of(
                        new TransferLineRDto(SOAP_ID, new BigDecimal("2")),
                        new TransferLineRDto(OIL_ID, new BigDecimal("0.5"))),
                Instant.now(),
                null);
    }
}
