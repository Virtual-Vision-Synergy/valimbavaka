package org.vvs.valimbavaka.feature.delivery.service.impl;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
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
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.vvs.valimbavaka.core.exception.ConflictException;
import org.vvs.valimbavaka.core.exception.NotFoundException;
import org.vvs.valimbavaka.feature.article.service.ArticleService;
import org.vvs.valimbavaka.feature.delivery.domain.DeliveryCustomer;
import org.vvs.valimbavaka.feature.delivery.domain.DeliveryGoodsReturn;
import org.vvs.valimbavaka.feature.delivery.domain.DeliveryGoodsReturn.Extent;
import org.vvs.valimbavaka.feature.delivery.domain.DeliveryOrder;
import org.vvs.valimbavaka.feature.delivery.domain.DeliveryOrderCommand;
import org.vvs.valimbavaka.feature.delivery.domain.DeliveryOrderLineCommand;
import org.vvs.valimbavaka.feature.delivery.domain.DeliveryStatus;
import org.vvs.valimbavaka.feature.delivery.dto.DeliveryCancellationWDto;
import org.vvs.valimbavaka.feature.delivery.dto.DeliveryOrderUpdateWDto;
import org.vvs.valimbavaka.feature.delivery.mapper.DeliveryMapper;
import org.vvs.valimbavaka.feature.delivery.repository.DeliveryOrderRepository;
import org.vvs.valimbavaka.feature.journal.domain.JournalAction;
import org.vvs.valimbavaka.feature.journal.service.JournalService;
import org.vvs.valimbavaka.feature.user.dto.UserRDto;
import org.vvs.valimbavaka.feature.user.service.UserService;

@ExtendWith(MockitoExtension.class)
class DeliveryChangeServiceImplTest {

    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-11-09T07:00:00Z"), ZoneOffset.UTC);
    private static final LocalDate TODAY = LocalDate.of(2026, 11, 9);
    private static final UUID ORDER_ID = UUID.randomUUID();
    private static final UUID TOJO_ID = UUID.randomUUID();
    private static final UUID ANDO_ID = UUID.randomUUID();
    private static final String PHONE = "034 12 345 67";
    private static final String ADDRESS = "Lot II J 45, rue Pasteur";

    @Mock
    private DeliveryOrderRepository orderRepository;

    @Mock
    private DeliveryMapper deliveryMapper;

    @Mock
    private DeliveryReturn deliveryReturn;

    @Mock
    private JournalService journalService;

    @Mock
    private UserService userService;

    @Mock
    private ArticleService articleService;

    @Mock
    private DeliveryDiscounts discounts;

    private DeliveryChangeServiceImpl sut;

    @BeforeEach
    void setUp() {
        sut = new DeliveryChangeServiceImpl(
                orderRepository,
                deliveryMapper,
                new DeliveryOrderPolicy(userService, articleService, discounts, CLOCK),
                new DeliveryStops(orderRepository),
                deliveryReturn,
                new DeliveryChangeLabels(userService),
                journalService);
        lenient().when(userService.getUserById(TOJO_ID)).thenReturn(driver("Tojo", "Nirina"));
        lenient().when(userService.getUserById(ANDO_ID)).thenReturn(driver("Ando", "Rabe"));
    }

    @Test
    void updateOrder_otherDriverAndDay_joinsTheEndOfTheNewRoundAndTracesItWithoutCustomerData() {
        // Arrange
        var order = found();
        when(userService.isActiveDriver(ANDO_ID)).thenReturn(true);
        when(orderRepository.nextStopNumber(ANDO_ID, TODAY.plusDays(1))).thenReturn(5);
        var request = new DeliveryOrderUpdateWDto(
                ANDO_ID, TODAY.plusDays(1), "033 11 222 33", "Lot 3, Analakely", "Ivandry", null);

        // Act
        sut.updateOrder(ORDER_ID, request);

        // Assert
        assertThat(order.getDriverId()).isEqualTo(ANDO_ID);
        assertThat(order.getStopNumber()).isEqualTo(5);
        verify(journalService)
                .record(
                        eq(JournalAction.UPDATE),
                        eq("DELIVERY_ORDER"),
                        isNull(),
                        eq("Modification de la commande à livrer LIV-0042 : livreur Tojo Nirina → Ando Rabe, "
                                + "date 09/11/2026 → 10/11/2026, adresse, téléphone (arrêt 5)"));
    }

    @Test
    void updateOrder_addressOnly_keepsItsPositionInTheRound() {
        // Arrange
        var order = found();
        var request = new DeliveryOrderUpdateWDto(TOJO_ID, TODAY, PHONE, "Lot 3, Analakely", "Ivandry", 0L);

        // Act
        sut.updateOrder(ORDER_ID, request);

        // Assert
        assertThat(order.getAddress()).isEqualTo("Lot 3, Analakely");
        assertThat(order.getStopNumber()).isEqualTo(1);
        verify(orderRepository, never()).nextStopNumber(any(), any());
    }

    @Test
    void updateOrder_nothingChanged_writesNoJournalLine() {
        // Arrange
        found();

        // Act
        sut.updateOrder(ORDER_ID, new DeliveryOrderUpdateWDto(TOJO_ID, TODAY, PHONE, ADDRESS, "Ivandry", null));

        // Assert
        verify(journalService, never()).record(any(), any(), any(), any());
    }

    @Test
    void updateOrder_readBeforeAnotherChange_throwsConflict() {
        // Arrange
        found();
        var request = new DeliveryOrderUpdateWDto(TOJO_ID, TODAY, PHONE, "Lot 3", null, 7L);

        // Act + Assert
        assertThatThrownBy(() -> sut.updateOrder(ORDER_ID, request)).isInstanceOf(ConflictException.class);
        verify(journalService, never()).record(any(), any(), any(), any());
    }

    @Test
    void updateOrder_deliveredOrder_throwsConflict() {
        // Arrange
        found().deliver(UUID.randomUUID(), null);
        var request = new DeliveryOrderUpdateWDto(TOJO_ID, TODAY, PHONE, "Lot 3", null, null);

        // Act + Assert
        assertThatThrownBy(() -> sut.updateOrder(ORDER_ID, request)).isInstanceOf(ConflictException.class);
    }

    @Test
    void updateOrder_unknownOrder_throwsNotFound() {
        // Arrange
        when(orderRepository.findById(ORDER_ID)).thenReturn(Optional.empty());
        var request = new DeliveryOrderUpdateWDto(TOJO_ID, TODAY, PHONE, ADDRESS, null, null);

        // Act + Assert
        assertThatThrownBy(() -> sut.updateOrder(ORDER_ID, request)).isInstanceOf(NotFoundException.class);
    }

    @Test
    void cancelOrder_goodsNotLeft_cancelsWithItsReasonAndLeavesTheStock() {
        // Arrange
        var order = found();

        // Act
        sut.cancelOrder(ORDER_ID, new DeliveryCancellationWDto("  Le client a renoncé ", null));

        // Assert
        assertThat(order.getStatus()).isEqualTo(DeliveryStatus.CANCELLED);
        assertThat(order.getCancellationReason()).isEqualTo("Le client a renoncé");
        verify(deliveryReturn, never()).record(any());
        verify(journalService)
                .record(
                        eq(JournalAction.CANCEL),
                        eq("DELIVERY_ORDER"),
                        isNull(),
                        eq("Annulation de la commande à livrer LIV-0042 : articles non partis, stock inchangé. "
                                + "Motif : Le client a renoncé"));
    }

    @Test
    void cancelOrder_goodsAlreadyMoved_returnsThemToTheWarehouse() {
        // Arrange
        var order = found();
        var returnId = UUID.randomUUID();
        when(deliveryReturn.record(order)).thenReturn(new DeliveryGoodsReturn(returnId, Extent.COMPLETE));

        // Act
        sut.cancelOrder(ORDER_ID, new DeliveryCancellationWDto("Doublon", true));

        // Assert
        assertThat(order.getReturnTransferId()).isEqualTo(returnId);
    }

    @Test
    void cancelOrder_alreadyCancelled_throwsConflictAndMovesNoStock() {
        // Arrange
        found().cancel("Doublon", null);
        var request = new DeliveryCancellationWDto("Encore", true);

        // Act + Assert
        assertThatThrownBy(() -> sut.cancelOrder(ORDER_ID, request)).isInstanceOf(ConflictException.class);
        verify(deliveryReturn, never()).record(any());
        verify(journalService, never()).record(any(), anyString(), any(), anyString());
    }

    private DeliveryOrder found() {
        var customer = new DeliveryCustomer("Rakoto Be", PHONE, ADDRESS, "Ivandry");
        var line = new DeliveryOrderLineCommand(UUID.randomUUID(), new BigDecimal("2"), new BigDecimal("8500.00"));
        var command = new DeliveryOrderCommand(customer, TOJO_ID, TODAY, null, List.of(line));
        var order = DeliveryOrder.create("LIV-0042", 1, command);
        when(orderRepository.findById(ORDER_ID)).thenReturn(Optional.of(order));
        return order;
    }

    private static UserRDto driver(String firstName, String lastName) {
        var now = Instant.parse("2026-11-01T07:00:00Z");
        return new UserRDto(
                UUID.randomUUID(),
                "livreur@valimbavaka.mg",
                firstName,
                lastName,
                null,
                null,
                null,
                null,
                true,
                false,
                now,
                now);
    }
}
