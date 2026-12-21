package org.vvs.valimbavaka.feature.sale.service.impl;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.vvs.valimbavaka.feature.sale.domain.PaymentMethod;
import org.vvs.valimbavaka.feature.sale.dto.SalePaymentTotalRDto;
import org.vvs.valimbavaka.feature.sale.repository.SalePaymentRepository;
import org.vvs.valimbavaka.shared.operation.OperationStatus;

@ExtendWith(MockitoExtension.class)
class SalePaymentServiceImplTest {

    private static final LocalDate TODAY = LocalDate.of(2026, 12, 21);
    private static final UUID STORE = UUID.randomUUID();

    @Mock
    private SalePaymentRepository salePaymentRepository;

    private SalePaymentServiceImpl sut;

    @BeforeEach
    void setUp() {
        sut = new SalePaymentServiceImpl(salePaymentRepository);
    }

    @Test
    void getPaymentTotals_refundOfTheDay_isDeductedFromItsOwnMethodOnly() {
        // Arrange
        stub(
                List.of(total(PaymentMethod.CASH, "10000"), total(PaymentMethod.MVOLA, "4000")),
                List.of(total(PaymentMethod.CASH, "3000")));

        // Act + Assert
        assertThat(sut.getPaymentTotals(TODAY))
                .containsExactly(total(PaymentMethod.CASH, "7000"), total(PaymentMethod.MVOLA, "4000"));
    }

    @Test
    void getPaymentTotals_refundWithoutSale_isNegative() {
        // Arrange
        stub(List.of(), List.of(total(PaymentMethod.CARD, "2500.50")));

        // Act + Assert
        assertThat(sut.getPaymentTotals(TODAY)).containsExactly(total(PaymentMethod.CARD, "-2500.50"));
    }

    private void stub(List<SalePaymentTotalRDto> recorded, List<SalePaymentTotalRDto> refunded) {
        var counted = Set.of(OperationStatus.VALIDATED, OperationStatus.REVERSED);
        when(salePaymentRepository.recordedOn(TODAY, counted)).thenReturn(recorded);
        when(salePaymentRepository.refundedOn(TODAY)).thenReturn(refunded);
    }

    private static SalePaymentTotalRDto total(PaymentMethod method, String amount) {
        return new SalePaymentTotalRDto(STORE, method, new BigDecimal(amount));
    }
}
