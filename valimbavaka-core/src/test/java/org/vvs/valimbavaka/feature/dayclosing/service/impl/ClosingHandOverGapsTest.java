package org.vvs.valimbavaka.feature.dayclosing.service.impl;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.vvs.valimbavaka.feature.day.domain.DayStatus;
import org.vvs.valimbavaka.feature.day.dto.BusinessDayRDto;
import org.vvs.valimbavaka.feature.day.service.BusinessDayService;
import org.vvs.valimbavaka.feature.dayclosing.domain.ClosingGap;
import org.vvs.valimbavaka.feature.dayclosing.domain.ClosingGapStatus;
import org.vvs.valimbavaka.feature.dayclosing.domain.CountAuthor;
import org.vvs.valimbavaka.feature.dayclosing.repository.ClosingGapRepository;
import org.vvs.valimbavaka.feature.withdrawal.service.HandOverGapRecorder.HandOverGap;

/** DEP-04: prepared cash that was not all received is a gap to review. */
@ExtendWith(MockitoExtension.class)
class ClosingHandOverGapsTest {

    private static final LocalDate DAY = LocalDate.of(2026, 12, 26);
    private static final UUID HANTA = UUID.randomUUID();
    private static final UUID MIORA = UUID.randomUUID();

    @Mock
    private BusinessDayService businessDayService;

    @Mock
    private ClosingGapRepository gapRepository;

    @Mock
    private ClosingAuthor closingAuthor;

    private ClosingHandOverGaps sut;

    @BeforeEach
    void setUp() {
        when(businessDayService.findDay(DAY))
                .thenReturn(
                        new BusinessDayRDto(UUID.randomUUID(), DAY, DayStatus.CLOSED, List.of(), Instant.EPOCH, null));
        when(closingAuthor.current()).thenReturn(new CountAuthor(MIORA, true));
        sut = new ClosingHandOverGaps(
                businessDayService, gapRepository, closingAuthor, Clock.fixed(Instant.EPOCH, ZoneOffset.UTC));
    }

    @Test
    void record_preparedByASeller_waitsInTheNameOfTheSeller() {
        // Act
        sut.record(handOver(HANTA));

        // Assert
        var gap = saved();
        assertThat(gap.getStatus()).isEqualTo(ClosingGapStatus.TO_REVIEW);
        assertThat(gap.getCountedBy()).isEqualTo(HANTA);
        assertThat(gap.getValueAmount()).isEqualByComparingTo("-29420");
        assertThat(gap.getNote()).isEqualTo("Décaissement DEC-0005");
    }

    @Test
    void record_preparedByTheAdministratorWhoConfirms_isReviewedAtOnce() {
        // Act
        sut.record(handOver(MIORA));

        // Assert
        assertThat(saved().getStatus()).isEqualTo(ClosingGapStatus.REVIEWED);
    }

    private ClosingGap saved() {
        var gap = ArgumentCaptor.forClass(ClosingGap.class);
        verify(gapRepository).save(gap.capture());
        return gap.getValue();
    }

    private static HandOverGap handOver(UUID preparedBy) {
        return new HandOverGap(
                UUID.randomUUID(),
                "DEC-0005",
                DAY,
                UUID.randomUUID(),
                new BigDecimal("929420"),
                new BigDecimal("900000"),
                preparedBy);
    }
}
