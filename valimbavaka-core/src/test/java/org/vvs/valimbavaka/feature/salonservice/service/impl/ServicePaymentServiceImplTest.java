package org.vvs.valimbavaka.feature.salonservice.service.impl;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.vvs.valimbavaka.feature.referential.service.ReferentialService;
import org.vvs.valimbavaka.feature.salonservice.domain.ServicePayment;
import org.vvs.valimbavaka.feature.salonservice.dto.ServicePaymentTotalRDto;
import org.vvs.valimbavaka.feature.salonservice.repository.ServicePaymentTotal;
import org.vvs.valimbavaka.feature.salonservice.repository.ServiceRecordRepository;

@ExtendWith(MockitoExtension.class)
class ServicePaymentServiceImplTest {

    private static final LocalDate DAY = LocalDate.of(2026, 12, 24);
    private static final Instant FROM = Instant.parse("2026-12-23T21:00:00Z");
    private static final Instant TO = Instant.parse("2026-12-24T21:00:00Z");
    private static final UUID STORE_ID = UUID.randomUUID();

    @Mock
    private ServiceRecordRepository serviceRecordRepository;

    @Mock
    private ReferentialService referentialService;

    private ServicePaymentServiceImpl sut;

    @BeforeEach
    void setUp() {
        sut = new ServicePaymentServiceImpl(serviceRecordRepository, referentialService);
    }

    @Test
    void getPaymentTotals_twoMethods_areBothInTheShopTill() {
        // Arrange
        when(serviceRecordRepository.paymentTotalsBetween(FROM, TO))
                .thenReturn(List.of(
                        new ServicePaymentTotal(ServicePayment.CASH, new BigDecimal("50000")),
                        new ServicePaymentTotal(ServicePayment.MVOLA, new BigDecimal("15000"))));
        when(referentialService.findStockLocationId("STORE")).thenReturn(Optional.of(STORE_ID));

        // Act
        var totals = sut.getPaymentTotals(DAY);

        // Assert
        assertThat(totals)
                .containsExactly(
                        new ServicePaymentTotalRDto(STORE_ID, ServicePayment.CASH, new BigDecimal("50000")),
                        new ServicePaymentTotalRDto(STORE_ID, ServicePayment.MVOLA, new BigDecimal("15000")));
    }

    @Test
    void getPaymentTotals_noServiceOfTheDay_isEmpty() {
        // Arrange
        when(serviceRecordRepository.paymentTotalsBetween(FROM, TO)).thenReturn(List.of());

        // Act + Assert
        assertThat(sut.getPaymentTotals(DAY)).isEmpty();
        verifyNoInteractions(referentialService);
    }
}
