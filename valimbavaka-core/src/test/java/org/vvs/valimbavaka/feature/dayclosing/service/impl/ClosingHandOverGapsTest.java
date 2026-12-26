package org.vvs.valimbavaka.feature.dayclosing.service.impl;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.clearInvocations;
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
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.vvs.valimbavaka.feature.day.domain.DayStatus;
import org.vvs.valimbavaka.feature.day.dto.BusinessDayRDto;
import org.vvs.valimbavaka.feature.day.service.BusinessDayService;
import org.vvs.valimbavaka.feature.dayclosing.domain.ClosingGap;
import org.vvs.valimbavaka.feature.dayclosing.domain.ClosingGapReview;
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
        lenient()
                .when(businessDayService.findDay(DAY))
                .thenReturn(
                        new BusinessDayRDto(UUID.randomUUID(), DAY, DayStatus.CLOSED, List.of(), Instant.EPOCH, null));
        lenient().when(closingAuthor.current()).thenReturn(new CountAuthor(MIORA, true));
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

    @Test
    void correct_reviewedGap_followsTheAmountAndWaitsAgain() {
        // Arrange
        var gap = known(HANTA, "900000");
        gap.review(new ClosingGapReview(null, "retenue", Instant.EPOCH, MIORA));

        // Act
        sut.correct(handOver(HANTA, "929000"), "chiffres inversés");

        // Assert
        assertThat(saved()).isSameAs(gap);
        assertThat(gap.getValueAmount()).isEqualByComparingTo("-420");
        assertThat(gap.getStatus()).isEqualTo(ClosingGapStatus.TO_REVIEW);
        assertThat(gap.getReviewNote()).isNull();
        assertThat(gap.getReviewedAt()).isNull();
    }

    @Test
    void correct_wholeAmountReceived_closesTheGapWithTheMotive() {
        // Arrange
        var gap = known(HANTA, "900000");

        // Act
        sut.correct(handOver(HANTA, "929420.00"), "chiffres inversés");

        // Assert
        assertThat(gap.getValueAmount()).isEqualByComparingTo("0");
        assertThat(gap.getStatus()).isEqualTo(ClosingGapStatus.REVIEWED);
        assertThat(gap.getReviewNote()).isEqualTo("chiffres inversés");
        assertThat(gap.getReviewedBy()).isEqualTo(MIORA);
    }

    @Test
    void correct_noGapBefore_createsItOnlyWhenTheAmountsDiffer() {
        // Arrange
        when(gapRepository.findByWithdrawalId(any())).thenReturn(Optional.empty());

        // Act + Assert
        sut.correct(handOver(HANTA, "929420"), "chiffres inversés");
        verify(gapRepository, never()).save(any());

        sut.correct(handOver(HANTA, "900000"), "chiffres inversés");
        assertThat(saved().getValueAmount()).isEqualByComparingTo("-29420");
    }

    private ClosingGap known(UUID preparedBy, String received) {
        sut.record(handOver(preparedBy, received));
        var gap = saved();
        clearInvocations(gapRepository);
        when(gapRepository.findByWithdrawalId(any())).thenReturn(Optional.of(gap));
        return gap;
    }

    private ClosingGap saved() {
        var gap = ArgumentCaptor.forClass(ClosingGap.class);
        verify(gapRepository).save(gap.capture());
        return gap.getValue();
    }

    private static HandOverGap handOver(UUID preparedBy) {
        return handOver(preparedBy, "900000");
    }

    private static HandOverGap handOver(UUID preparedBy, String received) {
        return new HandOverGap(
                UUID.randomUUID(),
                "DEC-0005",
                DAY,
                UUID.randomUUID(),
                new BigDecimal("929420"),
                new BigDecimal(received),
                preparedBy);
    }
}
