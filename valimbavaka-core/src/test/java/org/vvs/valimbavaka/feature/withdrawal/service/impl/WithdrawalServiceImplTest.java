package org.vvs.valimbavaka.feature.withdrawal.service.impl;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.entry;
import static org.mockito.ArgumentMatchers.any;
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
import org.springframework.data.domain.AuditorAware;

import org.vvs.valimbavaka.core.exception.BusinessException;
import org.vvs.valimbavaka.core.exception.ConflictException;
import org.vvs.valimbavaka.core.exception.NotFoundException;
import org.vvs.valimbavaka.feature.day.service.BusinessDayService;
import org.vvs.valimbavaka.feature.journal.service.JournalService;
import org.vvs.valimbavaka.feature.referential.dto.StockLocationRDto;
import org.vvs.valimbavaka.feature.referential.service.ReferentialService;
import org.vvs.valimbavaka.feature.withdrawal.domain.Withdrawal;
import org.vvs.valimbavaka.feature.withdrawal.domain.WithdrawalDraft;
import org.vvs.valimbavaka.feature.withdrawal.domain.WithdrawalStatus;
import org.vvs.valimbavaka.feature.withdrawal.dto.WithdrawalWDto;
import org.vvs.valimbavaka.feature.withdrawal.mapper.WithdrawalMapper;
import org.vvs.valimbavaka.feature.withdrawal.repository.WithdrawalRepository;
import org.vvs.valimbavaka.feature.withdrawal.repository.WithdrawalTotal;
import org.vvs.valimbavaka.security.AuthenticatedUserLoader;
import org.vvs.valimbavaka.shared.dto.PageResponse;

@ExtendWith(MockitoExtension.class)
class WithdrawalServiceImplTest {

    private static final LocalDate TODAY = LocalDate.of(2026, 12, 23);
    private static final UUID WITHDRAWAL_ID = UUID.randomUUID();
    private static final StockLocationRDto WAREHOUSE =
            new StockLocationRDto(UUID.randomUUID(), "WAREHOUSE", "Entrepôt");

    @Mock
    private WithdrawalRepository withdrawalRepository;

    @Mock
    private WithdrawalMapper withdrawalMapper;

    @Mock
    private ReferentialService referentialService;

    @Mock
    private AuthenticatedUserLoader authenticatedUserLoader;

    @Mock
    private AuditorAware<UUID> auditorAware;

    @Mock
    private BusinessDayService businessDayService;

    @Mock
    private JournalService journalService;

    private WithdrawalPolicy policy;
    private WithdrawalServiceImpl sut;

    @BeforeEach
    void setUp() {
        var clock = Clock.fixed(Instant.parse("2026-12-23T09:00:00Z"), ZoneOffset.UTC);
        policy = new WithdrawalPolicy(referentialService, authenticatedUserLoader, auditorAware);
        sut = new WithdrawalServiceImpl(
                withdrawalRepository, withdrawalMapper, policy, businessDayService, journalService, clock);
    }

    @Test
    void recordWithdrawal_dayClosed_throwsConflictExceptionAndWritesNothing() {
        // Arrange
        when(businessDayService.requireOpenDay()).thenThrow(new ConflictException("déjà clôturée"));

        // Act + Assert
        assertThatThrownBy(() -> sut.recordWithdrawal(request(UUID.randomUUID())))
                .isInstanceOf(ConflictException.class);
        verifyNoInteractions(withdrawalRepository, journalService);
    }

    @Test
    void draft_warehouse_throwsBusinessException() {
        // Arrange
        when(referentialService.getStockLocations(any()))
                .thenReturn(new PageResponse<>(List.of(WAREHOUSE), 1, 100, 1, 1));

        // Act + Assert
        assertThatThrownBy(() -> policy.draft(request(WAREHOUSE.id()), TODAY))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("caisse active");
    }

    @Test
    void cancelWithdrawal_dayClosed_throwsConflictExceptionAndLeavesTheWithdrawal() {
        // Arrange
        var withdrawal = withdrawal();
        when(withdrawalRepository.findByIdForUpdate(WITHDRAWAL_ID)).thenReturn(Optional.of(withdrawal));
        when(businessDayService.lockOpenDay(TODAY)).thenThrow(new ConflictException("déjà clôturée"));

        // Act + Assert
        assertThatThrownBy(() -> sut.cancelWithdrawal(WITHDRAWAL_ID, "erreur")).isInstanceOf(ConflictException.class);
        assertThat(withdrawal.getStatus()).isEqualTo(WithdrawalStatus.VALIDATED);
        verifyNoInteractions(journalService);
    }

    @Test
    void cancelWithdrawal_unknown_throwsNotFoundException() {
        when(withdrawalRepository.findByIdForUpdate(WITHDRAWAL_ID)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> sut.cancelWithdrawal(WITHDRAWAL_ID, "erreur")).isInstanceOf(NotFoundException.class);
    }

    @Test
    void getSummary_severalTills_addsThemUp() {
        // Arrange
        when(withdrawalRepository.totalsBetween(TODAY, TODAY))
                .thenReturn(List.of(
                        new WithdrawalTotal(UUID.randomUUID(), 2, new BigDecimal("300000")),
                        new WithdrawalTotal(UUID.randomUUID(), 1, new BigDecimal("50000"))));

        // Act
        var summary = sut.getSummary(TODAY, TODAY);

        // Assert
        assertThat(summary.count()).isEqualTo(3);
        assertThat(summary.total()).isEqualByComparingTo("350000");
    }

    @Test
    void getCashTotals_withdrawalInOneTill_returnsItsAmountOnly() {
        // Arrange
        when(withdrawalRepository.totalsBetween(TODAY, TODAY))
                .thenReturn(List.of(new WithdrawalTotal(WITHDRAWAL_ID, 2, new BigDecimal("300000"))));

        // Act + Assert
        assertThat(sut.getCashTotals(TODAY)).containsExactly(entry(WITHDRAWAL_ID, new BigDecimal("300000")));
    }

    @Test
    void getSummary_periodBounds_accepts366DaysAndRejects367() {
        // Arrange
        when(withdrawalRepository.totalsBetween(any(), any())).thenReturn(List.of());

        // Act + Assert
        assertThat(sut.getSummary(TODAY.minusDays(365), TODAY).total()).isZero();
        assertThatThrownBy(() -> sut.getSummary(TODAY.minusDays(366), TODAY)).isInstanceOf(BusinessException.class);
        assertThatThrownBy(() -> sut.getSummary(TODAY, TODAY.minusDays(1))).isInstanceOf(BusinessException.class);
    }

    private static WithdrawalWDto request(UUID locationId) {
        return new WithdrawalWDto(new BigDecimal("300000"), locationId, "Le chef", null);
    }

    private static Withdrawal withdrawal() {
        var content = new WithdrawalDraft.Content(new BigDecimal("300000"), "Le chef", null);
        return Withdrawal.record("DEC-0001", new WithdrawalDraft(TODAY, UUID.randomUUID(), "Hanta R.", content));
    }
}
