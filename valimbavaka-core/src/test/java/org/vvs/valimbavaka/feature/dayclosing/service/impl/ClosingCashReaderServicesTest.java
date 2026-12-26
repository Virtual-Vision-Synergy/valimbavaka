package org.vvs.valimbavaka.feature.dayclosing.service.impl;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.vvs.valimbavaka.feature.day.service.BusinessDayService;
import org.vvs.valimbavaka.feature.dayclosing.repository.DayClosingCashRepository;
import org.vvs.valimbavaka.feature.expense.service.ExpenseService;
import org.vvs.valimbavaka.feature.sale.domain.PaymentMethod;
import org.vvs.valimbavaka.feature.sale.dto.SalePaymentTotalRDto;
import org.vvs.valimbavaka.feature.sale.service.SalePaymentService;
import org.vvs.valimbavaka.feature.salonservice.domain.ServicePayment;
import org.vvs.valimbavaka.feature.salonservice.dto.ServicePaymentTotalRDto;
import org.vvs.valimbavaka.feature.salonservice.service.ServicePaymentService;
import org.vvs.valimbavaka.feature.withdrawal.domain.WithdrawalStatus;
import org.vvs.valimbavaka.feature.withdrawal.dto.WithdrawalPreparationRDto;
import org.vvs.valimbavaka.feature.withdrawal.service.WithdrawalPreparationService;
import org.vvs.valimbavaka.feature.withdrawal.service.WithdrawalService;

/** SRV-05: the salon services are part of the cash of the closing. */
@ExtendWith(MockitoExtension.class)
class ClosingCashReaderServicesTest {

    private static final LocalDate DAY = LocalDate.of(2026, 12, 24);
    private static final UUID STORE = UUID.randomUUID();

    @Mock
    private BusinessDayService businessDayService;

    @Mock
    private SalePaymentService salePaymentService;

    @Mock
    private ServicePaymentService servicePaymentService;

    @Mock
    private ExpenseService expenseService;

    @Mock
    private WithdrawalService withdrawalService;

    @Mock
    private WithdrawalPreparationService preparationService;

    @Mock
    private DayClosingCashRepository cashRepository;

    @InjectMocks
    private ClosingCashReader sut;

    @Test
    void totals_salesAndServices_areAddedInTheSameTill() {
        // Arrange
        when(salePaymentService.getPaymentTotals(DAY))
                .thenReturn(List.of(new SalePaymentTotalRDto(STORE, PaymentMethod.CASH, new BigDecimal("20000"))));
        when(servicePaymentService.getPaymentTotals(DAY))
                .thenReturn(List.of(
                        new ServicePaymentTotalRDto(STORE, ServicePayment.CASH, new BigDecimal("35000")),
                        new ServicePaymentTotalRDto(STORE, ServicePayment.CARD, new BigDecimal("15000"))));
        when(expenseService.getCashTotals(DAY)).thenReturn(Map.of(STORE, new BigDecimal("5000")));
        when(withdrawalService.getCashTotals(DAY)).thenReturn(Map.of(STORE, new BigDecimal("10000")));

        // Act
        var totals = sut.totals(DAY).get(STORE);

        // Assert
        assertThat(totals.expected()).isEqualByComparingTo("40000");
        assertThat(totals.otherMethods()).isEqualByComparingTo("15000");
    }

    @Test
    void totals_cashPreparedAndCashPutBack_expectsThePreparedCashInTheCount() {
        // Arrange: 30 000 prepared tonight, 12 000 prepared yesterday and cancelled today
        when(salePaymentService.getPaymentTotals(DAY))
                .thenReturn(List.of(new SalePaymentTotalRDto(STORE, PaymentMethod.CASH, new BigDecimal("40000"))));
        when(preparationService.getReturnedTotals(DAY)).thenReturn(Map.of(STORE, new BigDecimal("12000")));
        when(preparationService.getPreparations(DAY))
                .thenReturn(Map.of(
                        STORE,
                        new WithdrawalPreparationRDto(
                                UUID.randomUUID(),
                                "DEC-0001",
                                STORE,
                                new BigDecimal("30000"),
                                WithdrawalStatus.PREPARED,
                                "Hanta R.",
                                Instant.EPOCH)));

        // Act
        var totals = sut.totals(DAY).get(STORE);

        // Assert
        assertThat(totals.expected()).isEqualByComparingTo("52000");
        assertThat(totals.prepared()).isEqualByComparingTo("30000");
    }
}
