package org.vvs.valimbavaka.feature.salonservice.service.impl;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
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
import org.springframework.test.util.ReflectionTestUtils;

import org.vvs.valimbavaka.core.exception.ConflictException;
import org.vvs.valimbavaka.core.exception.NotFoundException;
import org.vvs.valimbavaka.feature.commission.domain.CommissionSourceType;
import org.vvs.valimbavaka.feature.commission.service.CommissionService;
import org.vvs.valimbavaka.feature.day.service.BusinessDayService;
import org.vvs.valimbavaka.feature.journal.domain.JournalAction;
import org.vvs.valimbavaka.feature.journal.service.JournalService;
import org.vvs.valimbavaka.feature.salonservice.domain.ServicePayment;
import org.vvs.valimbavaka.feature.salonservice.domain.ServiceRecord;
import org.vvs.valimbavaka.feature.salonservice.domain.ServiceRecordDraft;
import org.vvs.valimbavaka.feature.salonservice.domain.ServiceRecordDraft.Place;
import org.vvs.valimbavaka.feature.salonservice.domain.ServiceRecordDraft.Seller;
import org.vvs.valimbavaka.feature.salonservice.domain.ServiceRecordDraft.ServiceCopy;
import org.vvs.valimbavaka.feature.salonservice.domain.ServiceRecordProduct;
import org.vvs.valimbavaka.feature.salonservice.domain.ServiceRecordStatus;
import org.vvs.valimbavaka.feature.salonservice.mapper.ServiceRecordMapper;
import org.vvs.valimbavaka.feature.salonservice.repository.ServiceRecordRepository;
import org.vvs.valimbavaka.feature.stock.domain.StockMovementCommand;
import org.vvs.valimbavaka.feature.stock.domain.StockMovementType;
import org.vvs.valimbavaka.feature.stock.service.StockMovementService;

@ExtendWith(MockitoExtension.class)
class ServiceCancellationServiceImplTest {

    private static final UUID RECORD_ID = UUID.randomUUID();
    private static final UUID OIL_ID = UUID.randomUUID();
    private static final UUID SALON_ID = UUID.randomUUID();
    private static final Instant NOW = Instant.parse("2026-12-24T09:00:00Z");

    @Mock
    private ServiceRecordRepository serviceRecordRepository;

    @Mock
    private ServiceRecordMapper serviceRecordMapper;

    @Mock
    private BusinessDayService businessDayService;

    @Mock
    private StockMovementService stockMovementService;

    @Mock
    private CommissionService commissionService;

    @Mock
    private JournalService journalService;

    private ServiceCancellationServiceImpl sut;

    @BeforeEach
    void setUp() {
        sut = new ServiceCancellationServiceImpl(
                serviceRecordRepository,
                serviceRecordMapper,
                businessDayService,
                stockMovementService,
                commissionService,
                journalService,
                Clock.fixed(NOW, ZoneOffset.UTC));
    }

    @Test
    void cancelService_openDay_putsBackTheStockCancelsTheCommissionAndTracesTheReason() {
        // Arrange : 22:30 UTC le 23 = 01:30 le 24 décembre à Antananarivo
        var serviceRecord = serviceRecord("2026-12-23T22:30:00Z");
        when(serviceRecordRepository.findByIdForUpdate(RECORD_ID)).thenReturn(Optional.of(serviceRecord));

        // Act
        sut.cancelService(RECORD_ID, "  Saisie deux fois  ");

        // Assert
        assertThat(serviceRecord.getStatus()).isEqualTo(ServiceRecordStatus.CANCELLED);
        assertThat(serviceRecord.getCancelReason()).isEqualTo("Saisie deux fois");
        assertThat(serviceRecord.getCancelledAt()).isEqualTo(NOW);
        verify(businessDayService).lockOpenDay(LocalDate.of(2026, 12, 24));
        verify(stockMovementService)
                .recordAll(List.of(new StockMovementCommand(
                        OIL_ID, SALON_ID, StockMovementType.TRADE_SHOW, new BigDecimal("0.015"), RECORD_ID)));
        verify(commissionService).cancelBySource(CommissionSourceType.SERVICE_RECORD, RECORD_ID);
        verify(journalService)
                .record(
                        eq(JournalAction.CANCEL),
                        eq("SERVICE_RECORD"),
                        eq(RECORD_ID),
                        contains("PRE-0042 annulée (Saisie deux fois)"));
    }

    @Test
    void cancelService_dayClosed_isRefusedAndChangesNothing() {
        // Arrange
        var serviceRecord = serviceRecord("2026-12-23T09:00:00Z");
        when(serviceRecordRepository.findByIdForUpdate(RECORD_ID)).thenReturn(Optional.of(serviceRecord));
        when(businessDayService.lockOpenDay(LocalDate.of(2026, 12, 23)))
                .thenThrow(new ConflictException("La journée du 23/12/2026 est déjà clôturée."));

        // Act + Assert
        assertThatThrownBy(() -> sut.cancelService(RECORD_ID, "doublon"))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("23/12/2026");
        assertThat(serviceRecord.getStatus()).isEqualTo(ServiceRecordStatus.VALIDATED);
        verifyNoInteractions(stockMovementService, commissionService, journalService);
    }

    @Test
    void cancelService_alreadyCancelled_throwsConflictWithoutASecondStockMovement() {
        // Arrange
        var serviceRecord = serviceRecord("2026-12-24T07:00:00Z");
        serviceRecord.cancel("doublon", NOW);
        when(serviceRecordRepository.findByIdForUpdate(RECORD_ID)).thenReturn(Optional.of(serviceRecord));

        // Act + Assert
        assertThatThrownBy(() -> sut.cancelService(RECORD_ID, "encore"))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("PRE-0042");
        verifyNoInteractions(stockMovementService, commissionService, journalService);
    }

    @Test
    void cancelService_unknownId_throwsNotFoundException() {
        // Arrange
        when(serviceRecordRepository.findByIdForUpdate(RECORD_ID)).thenReturn(Optional.empty());

        // Act + Assert
        assertThatThrownBy(() -> sut.cancelService(RECORD_ID, "x")).isInstanceOf(NotFoundException.class);
        verifyNoInteractions(businessDayService, stockMovementService, commissionService, journalService);
    }

    private static ServiceRecord serviceRecord(String createdAt) {
        var oil = ServiceRecordProduct.of(OIL_ID, "ART-0001", "Huile de coco", new BigDecimal("0.015"));
        var serviceRecord = ServiceRecord.record(
                "PRE-0042",
                new ServiceRecordDraft(
                        UUID.randomUUID(),
                        new ServiceCopy("Soin visage", 45, new BigDecimal("35000")),
                        new Seller(UUID.randomUUID(), "Miora Andria"),
                        new Place(UUID.randomUUID(), SALON_ID),
                        null,
                        null,
                        ServicePayment.CASH,
                        List.of(oil)));
        ReflectionTestUtils.setField(serviceRecord, "id", RECORD_ID);
        ReflectionTestUtils.setField(serviceRecord, "createdAt", Instant.parse(createdAt));
        return serviceRecord;
    }
}
