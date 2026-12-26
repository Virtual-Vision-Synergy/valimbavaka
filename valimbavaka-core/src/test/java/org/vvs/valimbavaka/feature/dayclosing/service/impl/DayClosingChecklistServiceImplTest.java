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

import org.vvs.valimbavaka.feature.day.service.BusinessDayService;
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
    private BusinessDayService businessDayService;

    @Mock
    private DeliveryDayService deliveryDayService;

    @Mock
    private ShootingSummaryService shootingSummaryService;

    @Test
    void getChecklist_mixedStatuses_countsDeliveredFailedAndCancelledAsDone() {
        // Arrange
        var sut = sut();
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
        assertThat(sut.getChecklist(null)).isEqualTo(new ClosingChecklistRDto(7, 10, 2, null, null));
    }

    @Test
    void getChecklist_forgottenDay_countsTheDeliveriesOfThatDayAndNamesIt() {
        // Arrange
        var sut = sut();
        var forgotten = LocalDate.of(2026, 12, 20);
        when(deliveryDayService.countByStatus(forgotten)).thenReturn(Map.of(DeliveryStatus.DELIVERED, 3L));
        when(shootingSummaryService.getSummary())
                .thenReturn(new ShootingSummaryRDto(0, 0, BigDecimal.ZERO, BigDecimal.ZERO));
        when(businessDayService.findForgottenDate()).thenReturn(forgotten);
        when(businessDayService.findBlockingDate(forgotten)).thenReturn(forgotten.minusDays(1));

        // Act + Assert
        assertThat(sut.getChecklist(forgotten))
                .isEqualTo(new ClosingChecklistRDto(3, 3, 0, forgotten, forgotten.minusDays(1)));
    }

    private DayClosingChecklistServiceImpl sut() {
        return new DayClosingChecklistServiceImpl(
                businessDayService, deliveryDayService, shootingSummaryService, Clock.fixed(NOW, ZoneOffset.UTC));
    }
}
