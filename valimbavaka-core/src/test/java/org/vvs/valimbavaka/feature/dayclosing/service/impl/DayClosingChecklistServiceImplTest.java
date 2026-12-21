package org.vvs.valimbavaka.feature.dayclosing.service.impl;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.vvs.valimbavaka.feature.dayclosing.dto.ClosingChecklistRDto;
import org.vvs.valimbavaka.feature.delivery.domain.DeliveryStatus;
import org.vvs.valimbavaka.feature.delivery.service.DeliveryDayService;
import org.vvs.valimbavaka.feature.shooting.dto.ShootingSummaryRDto;
import org.vvs.valimbavaka.feature.shooting.service.ShootingSummaryService;

@ExtendWith(MockitoExtension.class)
class DayClosingChecklistServiceImplTest {

    /** 21/12/2026 at 00:30 in Antananarivo, still the 20th in UTC. */
    private static final Instant NOW = Instant.parse("2026-12-20T21:30:00Z");

    @Mock
    private DeliveryDayService deliveryDayService;

    @Mock
    private ShootingSummaryService shootingSummaryService;

    @Test
    void getChecklist_mixedStatuses_countsDeliveredFailedAndCancelledAsDone() {
        // Arrange
        var sut = new DayClosingChecklistServiceImpl(
                deliveryDayService, shootingSummaryService, Clock.fixed(NOW, ZoneOffset.UTC));
        when(deliveryDayService.countByStatus(LocalDate.of(2026, 12, 21)))
                .thenReturn(Map.of(
                        DeliveryStatus.TO_PREPARE, 1L,
                        DeliveryStatus.ON_ROUND, 2L,
                        DeliveryStatus.DELIVERED, 5L,
                        DeliveryStatus.FAILED, 1L,
                        DeliveryStatus.CANCELLED, 1L));
        when(shootingSummaryService.getSummary())
                .thenReturn(new ShootingSummaryRDto(4, 2, BigDecimal.ZERO, BigDecimal.ZERO));

        // Act + Assert
        assertThat(sut.getChecklist()).isEqualTo(new ClosingChecklistRDto(7, 10, 2));
    }
}
