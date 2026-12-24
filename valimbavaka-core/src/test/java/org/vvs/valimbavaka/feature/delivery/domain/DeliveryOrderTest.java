package org.vvs.valimbavaka.feature.delivery.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import org.vvs.valimbavaka.core.exception.ConflictException;

class DeliveryOrderTest {

    private static final UUID DRIVER_ID = UUID.randomUUID();
    private static final LocalDate DAY = LocalDate.of(2026, 11, 9);
    private static final Duration WINDOW = Duration.ofMinutes(5);

    @Test
    void create_twoLines_startsToPrepareWithTheAmountToCollect() {
        // Arrange
        var command = command(
                new DeliveryOrderLineCommand(UUID.randomUUID(), new BigDecimal("2"), new BigDecimal("8500.00")),
                new DeliveryOrderLineCommand(UUID.randomUUID(), new BigDecimal("0.333"), new BigDecimal("1000.00")));

        // Act
        var sut = DeliveryOrder.create("LIV-0007", 3, command);

        // Assert
        assertThat(sut.getNumber()).isEqualTo("LIV-0007");
        assertThat(sut.getStatus()).isEqualTo(DeliveryStatus.TO_PREPARE);
        assertThat(sut.getStopNumber()).isEqualTo(3);
        assertThat(sut.getDriverId()).isEqualTo(DRIVER_ID);
        assertThat(sut.getScheduledDate()).isEqualTo(DAY);
        assertThat(sut.getCustomerName()).isEqualTo("Rakoto Be");
        assertThat(sut.getDistrict()).isEqualTo("Ivandry");
        assertThat(sut.getLines()).hasSize(2);
        assertThat(sut.getLines().get(1).getAmount()).isEqualByComparingTo("333.00");
        assertThat(sut.getAmount()).isEqualByComparingTo("17333.00");
    }

    @Test
    void create_promotionOnOneArticle_takesTheDiscountOffTheAmountAndKeepsItsShare() {
        // Arrange
        var covered = new DeliveryOrderLineCommand(UUID.randomUUID(), new BigDecimal("2"), new BigDecimal("30000.00"));
        var promotionId = UUID.randomUUID();
        var discount = new DeliveryDiscount(
                promotionId, new BigDecimal("10000"), Map.of(covered.articleId(), new BigDecimal("10000")));

        // Act
        var sut = DeliveryOrder.create("LIV-0001", 1, command(discount, covered, line()));

        // Assert
        assertThat(sut.getAmount()).isEqualByComparingTo("58500.00");
        assertThat(sut.getDiscountAmount()).isEqualByComparingTo("10000.00");
        assertThat(sut.getPromotionId()).isEqualTo(promotionId);
        assertThat(sut.getDiscount().shares())
                .containsExactly(Map.entry(covered.articleId(), new BigDecimal("10000.00")));
    }

    @Test
    void create_discountAboveThePrice_isCappedSoTheAmountIsZero() {
        // Arrange
        var line = line();
        var discount = new DeliveryDiscount(
                UUID.randomUUID(), new BigDecimal("9000"), Map.of(line.articleId(), new BigDecimal("9000")));

        // Act
        var sut = DeliveryOrder.create("LIV-0001", 1, command(discount, line));

        // Assert
        assertThat(sut.getDiscountAmount()).isEqualByComparingTo("8500.00");
        assertThat(sut.getAmount()).isEqualByComparingTo("0.00");
    }

    @Test
    void create_noPromotion_hasNoDiscount() {
        // Act
        var sut = DeliveryOrder.create("LIV-0001", 1, command(line()));

        // Assert
        assertThat(sut.getDiscountAmount()).isEqualByComparingTo("0.00");
        assertThat(sut.getPromotionId()).isNull();
        assertThat(sut.getDiscount()).isEqualTo(DeliveryDiscount.NONE);
    }

    @Test
    void getLines_afterCreation_isReadOnly() {
        // Arrange
        var sut = DeliveryOrder.create("LIV-0001", 1, command(line()));

        // Act + Assert
        assertThatThrownBy(() -> sut.getLines().clear()).isInstanceOf(UnsupportedOperationException.class);
    }

    @Test
    void deliver_orderOnRound_movesToDeliveredWithItsSale() {
        // Arrange
        var sut = DeliveryOrder.create("LIV-0001", 1, command(line()));
        sut.moveTo(DeliveryStatus.ON_ROUND);
        var saleId = UUID.randomUUID();

        // Act
        sut.deliver(saleId, null);

        // Assert
        assertThat(sut.getStatus()).isEqualTo(DeliveryStatus.DELIVERED);
        assertThat(sut.getSaleId()).isEqualTo(saleId);
    }

    @Test
    void deliver_orderToPrepare_movesToDeliveredInOneStep() {
        // Arrange
        var sut = DeliveryOrder.create("LIV-0001", 1, command(line()));

        // Act
        sut.deliver(UUID.randomUUID(), null);

        // Assert
        assertThat(sut.getStatus()).isEqualTo(DeliveryStatus.DELIVERED);
    }

    @Test
    void deliver_alreadyDeliveredOrder_throwsConflictAndKeepsTheFirstSale() {
        // Arrange
        var sut = DeliveryOrder.create("LIV-0001", 1, command(line()));
        var firstSaleId = UUID.randomUUID();
        sut.deliver(firstSaleId, null);

        // Act + Assert
        assertThatThrownBy(() -> sut.deliver(UUID.randomUUID(), null)).isInstanceOf(ConflictException.class);
        assertThat(sut.getSaleId()).isEqualTo(firstSaleId);
    }

    @Test
    void moveTo_allowedTransition_changesTheStatus() {
        // Arrange
        var sut = DeliveryOrder.create("LIV-0001", 1, command(line()));

        // Act
        sut.moveTo(DeliveryStatus.ON_ROUND);

        // Assert
        assertThat(sut.getStatus()).isEqualTo(DeliveryStatus.ON_ROUND);
    }

    @Test
    void moveTo_fromFinalStatus_throwsConflictAndKeepsTheStatus() {
        // Arrange
        var sut = DeliveryOrder.create("LIV-0001", 1, command(line()));
        sut.moveTo(DeliveryStatus.CANCELLED);

        // Act + Assert
        assertThatThrownBy(() -> sut.moveTo(DeliveryStatus.DELIVERED)).isInstanceOf(ConflictException.class);
        assertThat(sut.getStatus()).isEqualTo(DeliveryStatus.CANCELLED);
    }

    @Test
    void fail_orderOnRound_movesToFailedWithItsReasonCommentAndStockReturn() {
        // Arrange
        var sut = DeliveryOrder.create("LIV-0001", 1, command(line()));
        sut.moveTo(DeliveryStatus.ON_ROUND);
        var returnTransferId = UUID.randomUUID();

        // Act
        sut.fail(new DeliveryFailure(DeliveryFailureReason.REFUSED, "Colis abîmé"), returnTransferId);

        // Assert
        assertThat(sut.getStatus()).isEqualTo(DeliveryStatus.FAILED);
        assertThat(sut.getFailureReason()).isEqualTo(DeliveryFailureReason.REFUSED);
        assertThat(sut.getFailureNote()).isEqualTo("Colis abîmé");
        assertThat(sut.getReturnTransferId()).isEqualTo(returnTransferId);
    }

    @Test
    void fail_deliveredOrder_throwsConflictAndRecordsNoReason() {
        // Arrange
        var sut = DeliveryOrder.create("LIV-0001", 1, command(line()));
        sut.moveTo(DeliveryStatus.DELIVERED);
        var failure = new DeliveryFailure(DeliveryFailureReason.ABSENT, null);

        // Act + Assert
        assertThatThrownBy(() -> sut.fail(failure, UUID.randomUUID())).isInstanceOf(ConflictException.class);
        assertThat(sut.getStatus()).isEqualTo(DeliveryStatus.DELIVERED);
        assertThat(sut.getFailureReason()).isNull();
        assertThat(sut.getReturnTransferId()).isNull();
    }

    @Test
    void moveTo_toDelivered_remembersThePreviousStatus() {
        // Arrange
        var sut = DeliveryOrder.create("LIV-0001", 1, command(line()));
        sut.moveTo(DeliveryStatus.ON_ROUND);

        // Act
        sut.deliver(UUID.randomUUID(), null);

        // Assert
        assertThat(sut.getPreviousStatus()).isEqualTo(DeliveryStatus.ON_ROUND);
    }

    @Test
    void undo_deliveredOrderWithinTheWindow_restoresThePreviousStatusAndForgetsTheSale() {
        // Arrange
        var sut = delivered(Instant.parse("2026-11-11T08:00:00Z"));

        // Act
        sut.undo(Instant.parse("2026-11-11T08:04:59Z"), WINDOW);

        // Assert
        assertThat(sut.getStatus()).isEqualTo(DeliveryStatus.TO_PREPARE);
        assertThat(sut.getPreviousStatus()).isNull();
        assertThat(sut.getSaleId()).isNull();
    }

    @Test
    void undo_failedOrderWithinTheWindow_restoresThePreviousStatusAndForgetsTheFailure() {
        // Arrange
        var sut = DeliveryOrder.create("LIV-0001", 1, command(line()));
        sut.moveTo(DeliveryStatus.ON_ROUND);
        sut.fail(new DeliveryFailure(DeliveryFailureReason.ABSENT, "Portail fermé"), UUID.randomUUID());
        ReflectionTestUtils.setField(sut, "updatedAt", Instant.parse("2026-11-11T08:00:00Z"));

        // Act
        sut.undo(Instant.parse("2026-11-11T08:01:00Z"), WINDOW);

        // Assert
        assertThat(sut.getStatus()).isEqualTo(DeliveryStatus.ON_ROUND);
        assertThat(sut.getFailureReason()).isNull();
        assertThat(sut.getFailureNote()).isNull();
        assertThat(sut.getReturnTransferId()).isNull();
    }

    @Test
    void undo_exactlyAtTheEndOfTheWindow_isStillAccepted() {
        // Arrange
        var sut = delivered(Instant.parse("2026-11-11T08:00:00Z"));

        // Act
        sut.undo(Instant.parse("2026-11-11T08:05:00Z"), WINDOW);

        // Assert
        assertThat(sut.getStatus()).isEqualTo(DeliveryStatus.TO_PREPARE);
    }

    @Test
    void undo_afterTheWindow_throwsConflictAndKeepsTheDelivery() {
        // Arrange
        var sut = delivered(Instant.parse("2026-11-11T08:00:00Z"));
        var now = Instant.parse("2026-11-11T08:05:01Z");

        // Act + Assert
        assertThatThrownBy(() -> sut.undo(now, WINDOW))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("5 minute(s)");
        assertThat(sut.getStatus()).isEqualTo(DeliveryStatus.DELIVERED);
        assertThat(sut.getSaleId()).isNotNull();
    }

    @Test
    void undo_orderNeverDeliveredNorFailed_throwsConflict() {
        // Arrange
        var sut = DeliveryOrder.create("LIV-0001", 1, command(line()));
        ReflectionTestUtils.setField(sut, "updatedAt", Instant.parse("2026-11-11T08:00:00Z"));
        var now = Instant.parse("2026-11-11T08:01:00Z");

        // Act + Assert
        assertThatThrownBy(() -> sut.undo(now, WINDOW)).isInstanceOf(ConflictException.class);
        assertThat(sut.getStatus()).isEqualTo(DeliveryStatus.TO_PREPARE);
    }

    @Test
    void undo_alreadyUndone_throwsConflict() {
        // Arrange
        var sut = delivered(Instant.parse("2026-11-11T08:00:00Z"));
        var now = Instant.parse("2026-11-11T08:01:00Z");
        sut.undo(now, WINDOW);

        // Act + Assert
        assertThatThrownBy(() -> sut.undo(now, WINDOW)).isInstanceOf(ConflictException.class);
    }

    @Test
    void change_toPrepare_movesTheOrderToItsNewRoundAndAddress() {
        // Arrange
        var sut = DeliveryOrder.create("LIV-0001", 4, command(line()));
        var otherDriverId = UUID.randomUUID();
        var change = new DeliveryOrderChange(otherDriverId, DAY.plusDays(2), "033 11 222 33", "Lot 3", null);

        // Act
        sut.change(change, 2);

        // Assert
        assertThat(sut.getDriverId()).isEqualTo(otherDriverId);
        assertThat(sut.getScheduledDate()).isEqualTo(DAY.plusDays(2));
        assertThat(sut.getCustomerPhone()).isEqualTo("033 11 222 33");
        assertThat(sut.getAddress()).isEqualTo("Lot 3");
        assertThat(sut.getDistrict()).isNull();
        assertThat(sut.getStopNumber()).isEqualTo(2);
        assertThat(sut.getStatus()).isEqualTo(DeliveryStatus.TO_PREPARE);
    }

    @Test
    void change_orderOnRound_throwsConflict() {
        // Arrange
        var sut = DeliveryOrder.create("LIV-0001", 1, command(line()));
        sut.moveTo(DeliveryStatus.ON_ROUND);
        var change = new DeliveryOrderChange(DRIVER_ID, DAY, "033 11 222 33", "Lot 3", null);

        // Act + Assert
        assertThatThrownBy(() -> sut.change(change, 1)).isInstanceOf(ConflictException.class);
    }

    @Test
    void cancel_toPrepare_keepsTheReason() {
        // Arrange
        var sut = DeliveryOrder.create("LIV-0001", 1, command(line()));

        // Act
        sut.cancel("Le client a renoncé", null);

        // Assert
        assertThat(sut.getStatus()).isEqualTo(DeliveryStatus.CANCELLED);
        assertThat(sut.getCancellationReason()).isEqualTo("Le client a renoncé");
    }

    @Test
    void undo_deliveredOrder_forgetsHowTheCustomerPaid() {
        // Arrange
        var sut = DeliveryOrder.create("LIV-0001", 1, command(line()));
        sut.deliver(UUID.randomUUID(), DeliveryPayment.ORANGE_MONEY);
        ReflectionTestUtils.setField(sut, "updatedAt", Instant.parse("2026-11-11T08:00:00Z"));

        // Act
        sut.undo(Instant.parse("2026-11-11T08:01:00Z"), WINDOW);

        // Assert
        assertThat(sut.getPaymentMethod()).isNull();
    }

    private static DeliveryOrder delivered(Instant updatedAt) {
        var order = DeliveryOrder.create("LIV-0001", 1, command(line()));
        order.deliver(UUID.randomUUID(), null);
        ReflectionTestUtils.setField(order, "updatedAt", updatedAt);
        return order;
    }

    private static DeliveryOrderLineCommand line() {
        return new DeliveryOrderLineCommand(UUID.randomUUID(), BigDecimal.ONE, new BigDecimal("8500.00"));
    }

    private static DeliveryOrderCommand command(DeliveryOrderLineCommand... lines) {
        var customer = new DeliveryCustomer("Rakoto Be", "034 12 345 67", "Lot II J 45, rue Pasteur", "Ivandry");
        return new DeliveryOrderCommand(customer, DRIVER_ID, DAY, null, List.of(lines));
    }

    private static DeliveryOrderCommand command(DeliveryDiscount discount, DeliveryOrderLineCommand... lines) {
        var customer = new DeliveryCustomer("Rakoto Be", "034 12 345 67", "Lot II J 45, rue Pasteur", null);
        return new DeliveryOrderCommand(customer, DRIVER_ID, DAY, null, List.of(lines), discount);
    }
}
