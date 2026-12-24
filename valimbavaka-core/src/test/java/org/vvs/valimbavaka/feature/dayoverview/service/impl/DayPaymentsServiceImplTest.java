package org.vvs.valimbavaka.feature.dayoverview.service.impl;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import org.vvs.valimbavaka.feature.day.domain.DayStatus;
import org.vvs.valimbavaka.feature.day.dto.BusinessDayRDto;
import org.vvs.valimbavaka.feature.day.service.BusinessDayService;
import org.vvs.valimbavaka.feature.dayoverview.dto.DayPaymentRDto;
import org.vvs.valimbavaka.feature.sale.domain.PaymentMethod;
import org.vvs.valimbavaka.feature.sale.domain.SaleFilter;
import org.vvs.valimbavaka.feature.sale.dto.SaleMethodSummaryRDto;
import org.vvs.valimbavaka.feature.sale.service.SalePaymentService;
import org.vvs.valimbavaka.feature.salonservice.domain.ServicePayment;
import org.vvs.valimbavaka.feature.salonservice.dto.ServicePaymentTotalRDto;
import org.vvs.valimbavaka.feature.salonservice.service.ServicePaymentService;

@ExtendWith(MockitoExtension.class)
class DayPaymentsServiceImplTest {

    /** 21:30 UTC on 23 December = 00:30 on 24 December in Madagascar. */
    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-12-23T21:30:00Z"), ZoneOffset.UTC);

    private static final LocalDate TODAY = LocalDate.of(2026, 12, 24);
    private static final SaleFilter NO_FILTER = new SaleFilter(null, null, null);

    @Mock
    private BusinessDayService businessDayService;

    @Mock
    private SalePaymentService salePaymentService;

    @Mock
    private ServicePaymentService servicePaymentService;

    private DayPaymentsServiceImpl sut;

    @BeforeEach
    void setUp() {
        sut = new DayPaymentsServiceImpl(businessDayService, salePaymentService, servicePaymentService, CLOCK);
    }

    @AfterEach
    void signOut() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void getPayments_administrator_addsTheServicesAndTakesTheRefundsOff() {
        // Arrange
        signInWith(DayPaymentsServiceImpl.SEES_EXPECTED_CASH);
        when(salePaymentService.getMethodSummary(TODAY, null, null))
                .thenReturn(List.of(sales(PaymentMethod.CASH, 2, "22000", "3000")));
        when(servicePaymentService.getPaymentTotals(TODAY))
                .thenReturn(List.of(service(ServicePayment.CASH, "1000"), service(ServicePayment.CARD, "15000")));

        // Act
        var result = sut.getPayments(NO_FILTER);

        // Assert
        assertThat(result.businessDate()).isEqualTo(TODAY);
        assertThat(result.cashHidden()).isFalse();
        assertThat(result.payments())
                .containsExactly(
                        line(PaymentMethod.CASH, 2, "22000", "3000", "1000", "20000"),
                        line(PaymentMethod.CARD, 0, "0", "0", "15000", "15000"));
    }

    @Test
    void getPayments_sellerWhileTheDayIsOpen_hidesOnlyWhatGoesToTheTill() {
        // Arrange
        signInWith("sales.read");
        stubDay(DayStatus.OPEN);
        stubThreeMethods();

        // Act
        var result = sut.getPayments(NO_FILTER);

        // Assert
        assertThat(result.cashHidden()).isTrue();
        assertThat(result.payments())
                .containsExactly(
                        new DayPaymentRDto(PaymentMethod.CASH, 2, null, null, null, null),
                        line(PaymentMethod.MVOLA, 1, "8000", "0", "0", "8000"),
                        new DayPaymentRDto(PaymentMethod.ON_DELIVERY, 1, null, null, null, null));
    }

    @Test
    void getPayments_sellerOnceTheDayIsClosed_showsTheCash() {
        // Arrange
        signInWith("sales.read");
        stubDay(DayStatus.CLOSED);
        stubThreeMethods();

        // Act
        var result = sut.getPayments(NO_FILTER);

        // Assert
        assertThat(result.cashHidden()).isFalse();
        assertThat(result.payments().getFirst().net()).isEqualByComparingTo("22000");
    }

    @Test
    void getPayments_oneSeller_leavesTheSalonServicesOut() {
        // Arrange
        signInWith(DayPaymentsServiceImpl.SEES_EXPECTED_CASH);
        var seller = UUID.randomUUID();
        when(salePaymentService.getMethodSummary(TODAY, null, seller)).thenReturn(List.of());

        // Act + Assert
        assertThat(sut.getPayments(new SaleFilter(TODAY, null, seller)).payments())
                .isEmpty();
        verifyNoInteractions(servicePaymentService);
    }

    private void stubThreeMethods() {
        when(salePaymentService.getMethodSummary(TODAY, null, null))
                .thenReturn(List.of(
                        sales(PaymentMethod.CASH, 2, "22000", "0"),
                        sales(PaymentMethod.MVOLA, 1, "8000", "0"),
                        sales(PaymentMethod.ON_DELIVERY, 1, "5000", "0")));
        when(servicePaymentService.getPaymentTotals(TODAY)).thenReturn(List.of());
    }

    private void stubDay(DayStatus status) {
        var day = new BusinessDayRDto(UUID.randomUUID(), TODAY, status, List.of(), Instant.EPOCH, null);
        when(businessDayService.findDay(TODAY)).thenReturn(day);
    }

    private static void signInWith(String permission) {
        SecurityContextHolder.getContext()
                .setAuthentication(new TestingAuthenticationToken("compte", null, permission));
    }

    private static SaleMethodSummaryRDto sales(PaymentMethod method, long count, String sold, String refunded) {
        return new SaleMethodSummaryRDto(method, count, new BigDecimal(sold), new BigDecimal(refunded));
    }

    private static ServicePaymentTotalRDto service(ServicePayment payment, String amount) {
        return new ServicePaymentTotalRDto(UUID.randomUUID(), payment, new BigDecimal(amount));
    }

    /** Amounts: sold, refunded, services, net. */
    private static DayPaymentRDto line(PaymentMethod method, long count, String... amounts) {
        return new DayPaymentRDto(
                method,
                count,
                new BigDecimal(amounts[0]),
                new BigDecimal(amounts[1]),
                new BigDecimal(amounts[2]),
                new BigDecimal(amounts[3]));
    }
}
