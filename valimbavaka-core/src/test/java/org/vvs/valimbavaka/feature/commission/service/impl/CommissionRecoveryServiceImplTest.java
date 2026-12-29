package org.vvs.valimbavaka.feature.commission.service.impl;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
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
import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.vvs.valimbavaka.core.exception.ConflictException;
import org.vvs.valimbavaka.core.exception.NotFoundException;
import org.vvs.valimbavaka.feature.commission.domain.Commission;
import org.vvs.valimbavaka.feature.commission.domain.CommissionBase;
import org.vvs.valimbavaka.feature.commission.domain.CommissionRateSource;
import org.vvs.valimbavaka.feature.commission.domain.CommissionSource;
import org.vvs.valimbavaka.feature.commission.domain.CommissionSourceType;
import org.vvs.valimbavaka.feature.commission.domain.CommissionTerms;
import org.vvs.valimbavaka.feature.commission.domain.PurchaseCost;
import org.vvs.valimbavaka.feature.commission.mapper.CommissionMapper;
import org.vvs.valimbavaka.feature.commission.repository.CommissionRepository;
import org.vvs.valimbavaka.feature.journal.domain.JournalAction;
import org.vvs.valimbavaka.feature.journal.service.JournalService;

@ExtendWith(MockitoExtension.class)
class CommissionRecoveryServiceImplTest {

    private static final UUID COMMISSION_ID = UUID.randomUUID();
    private static final UUID SALE_ID = UUID.randomUUID();
    private static final UUID SELLER_ID = UUID.randomUUID();
    private static final UUID CHANNEL_ID = UUID.randomUUID();
    private static final UUID RULE_ID = UUID.randomUUID();
    private static final Instant NOW = Instant.parse("2026-12-28T08:00:00Z");

    @Mock
    private CommissionRepository commissionRepository;

    @Mock
    private CommissionMapper commissionMapper;

    @Mock
    private JournalService journalService;

    private CommissionRecoveryServiceImpl sut;

    @BeforeEach
    void setUp() {
        var clock = Clock.fixed(NOW, ZoneOffset.UTC);
        sut = new CommissionRecoveryServiceImpl(commissionRepository, commissionMapper, journalService, clock);
    }

    @Test
    void settle_validatedThenCancelled_keepsTheDateAndJournals() {
        // Arrange
        var commission = commission();
        commission.validate(NOW);
        commission.cancel();
        when(commissionRepository.findById(COMMISSION_ID)).thenReturn(Optional.of(commission));

        // Act
        sut.settle(COMMISSION_ID);

        // Assert
        assertThat(commission.getSettledAt()).isEqualTo(NOW);
        assertThat(commission.isToRecover()).isFalse();
        verify(journalService).record(eq(JournalAction.UPDATE), eq("COMMISSION"), any(), contains("VTE-0042"));
    }

    @Test
    void settle_cancelledWithoutValidation_throwsConflict() {
        // Arrange : jamais validée, donc jamais versée
        var commission = commission();
        commission.cancel();
        when(commissionRepository.findById(COMMISSION_ID)).thenReturn(Optional.of(commission));

        // Act + Assert
        assertThatThrownBy(() -> sut.settle(COMMISSION_ID)).isInstanceOf(ConflictException.class);
        verifyNoInteractions(journalService);
    }

    @Test
    void settle_unknownCommission_throwsNotFound() {
        // Arrange
        when(commissionRepository.findById(COMMISSION_ID)).thenReturn(Optional.empty());

        // Act + Assert
        assertThatThrownBy(() -> sut.settle(COMMISSION_ID)).isInstanceOf(NotFoundException.class);
    }

    private static Commission commission() {
        return Commission.calculate(sale(), "Miora Rakoto", terms());
    }

    private static CommissionSource sale() {
        return new CommissionSource(
                CommissionSourceType.SALE,
                SALE_ID,
                "VTE-0042",
                SELLER_ID,
                CHANNEL_ID,
                null,
                LocalDate.of(2026, 11, 8),
                new BigDecimal("25500.00"),
                new PurchaseCost(new BigDecimal("9361.50"), false));
    }

    private static CommissionTerms terms() {
        return new CommissionTerms(
                new BigDecimal("4.00"), CommissionBase.REVENUE, CommissionRateSource.SALES_CHANNEL, RULE_ID);
    }
}
