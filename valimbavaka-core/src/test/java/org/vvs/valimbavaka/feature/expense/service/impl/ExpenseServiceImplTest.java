package org.vvs.valimbavaka.feature.expense.service.impl;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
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
import org.springframework.data.domain.AuditorAware;

import org.vvs.valimbavaka.core.exception.BusinessException;
import org.vvs.valimbavaka.core.exception.ConflictException;
import org.vvs.valimbavaka.core.exception.NotFoundException;
import org.vvs.valimbavaka.feature.day.service.BusinessDayService;
import org.vvs.valimbavaka.feature.expense.domain.Expense;
import org.vvs.valimbavaka.feature.expense.domain.ExpenseCategory;
import org.vvs.valimbavaka.feature.expense.domain.ExpenseDraft;
import org.vvs.valimbavaka.feature.expense.domain.ExpensePayment;
import org.vvs.valimbavaka.feature.expense.domain.ExpenseStatus;
import org.vvs.valimbavaka.feature.expense.dto.ExpenseCategoryTotalRDto;
import org.vvs.valimbavaka.feature.expense.dto.ExpenseWDto;
import org.vvs.valimbavaka.feature.expense.mapper.ExpenseMapper;
import org.vvs.valimbavaka.feature.expense.repository.ExpenseRepository;
import org.vvs.valimbavaka.feature.expense.repository.ExpenseTotal;
import org.vvs.valimbavaka.feature.journal.service.JournalService;
import org.vvs.valimbavaka.feature.referential.dto.StockLocationRDto;
import org.vvs.valimbavaka.feature.referential.service.ReferentialService;
import org.vvs.valimbavaka.security.AuthenticatedUserLoader;
import org.vvs.valimbavaka.shared.dto.PageResponse;

@ExtendWith(MockitoExtension.class)
class ExpenseServiceImplTest {

    private static final LocalDate TODAY = LocalDate.of(2026, 12, 23);
    private static final UUID EXPENSE_ID = UUID.randomUUID();
    private static final StockLocationRDto WAREHOUSE =
            new StockLocationRDto(UUID.randomUUID(), "WAREHOUSE", "Entrepôt");

    @Mock
    private ExpenseRepository expenseRepository;

    @Mock
    private ExpenseMapper expenseMapper;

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

    private ExpensePolicy policy;
    private ExpenseServiceImpl sut;

    @BeforeEach
    void setUp() {
        var clock = Clock.fixed(Instant.parse("2026-12-23T09:00:00Z"), ZoneOffset.UTC);
        policy = new ExpensePolicy(referentialService, authenticatedUserLoader, auditorAware);
        sut = new ExpenseServiceImpl(
                expenseRepository, expenseMapper, policy, businessDayService, journalService, clock);
    }

    @Test
    void recordExpense_dayClosed_throwsConflictExceptionAndWritesNothing() {
        // Arrange
        when(businessDayService.requireOpenDay()).thenThrow(new ConflictException("déjà clôturée"));

        // Act + Assert
        assertThatThrownBy(() -> sut.recordExpense(request(UUID.randomUUID()), null))
                .isInstanceOf(ConflictException.class);
        verifyNoInteractions(expenseRepository, journalService);
    }

    @Test
    void recordExpense_requestKeyAlreadyRecorded_returnsTheFirstOneAndWritesNothing() {
        // Arrange : la journée n'est plus ouverte, le renvoi doit quand même retrouver la première saisie
        var key = UUID.randomUUID();
        var first = expense();
        when(expenseRepository.findByRequestKey(key)).thenReturn(Optional.of(first));
        when(referentialService.getStockLocations(any()))
                .thenReturn(new PageResponse<>(List.of(WAREHOUSE), 1, 100, 1, 1));

        // Act
        sut.recordExpense(request(UUID.randomUUID()), key);

        // Assert
        verify(expenseMapper).toRDto(eq(first), any());
        verify(expenseRepository, never()).save(any());
        verifyNoInteractions(businessDayService, journalService);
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
    void cancelExpense_dayClosed_throwsConflictExceptionAndLeavesTheExpense() {
        // Arrange
        var expense = expense();
        when(expenseRepository.findByIdForUpdate(EXPENSE_ID)).thenReturn(Optional.of(expense));
        when(businessDayService.lockOpenDay(TODAY)).thenThrow(new ConflictException("déjà clôturée"));

        // Act + Assert
        assertThatThrownBy(() -> sut.cancelExpense(EXPENSE_ID, "erreur")).isInstanceOf(ConflictException.class);
        assertThat(expense.getStatus()).isEqualTo(ExpenseStatus.VALIDATED);
        verifyNoInteractions(journalService);
    }

    @Test
    void cancelExpense_unknown_throwsNotFoundException() {
        when(expenseRepository.findByIdForUpdate(EXPENSE_ID)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> sut.cancelExpense(EXPENSE_ID, "erreur")).isInstanceOf(NotFoundException.class);
    }

    @Test
    void getSummary_severalMethods_groupsByCategoryTheHighestFirst() {
        // Arrange
        when(expenseRepository.totalsBetween(TODAY, TODAY))
                .thenReturn(List.of(
                        new ExpenseTotal(ExpenseCategory.MEAL, ExpensePayment.CASH, 2, new BigDecimal("15000")),
                        new ExpenseTotal(ExpenseCategory.TRANSPORT, ExpensePayment.CASH, 1, new BigDecimal("10000")),
                        new ExpenseTotal(ExpenseCategory.TRANSPORT, ExpensePayment.MVOLA, 1, new BigDecimal("8000"))));

        // Act
        var summary = sut.getSummary(TODAY, TODAY);

        // Assert
        assertThat(summary.count()).isEqualTo(4);
        assertThat(summary.total()).isEqualByComparingTo("33000");
        assertThat(summary.cashTotal()).isEqualByComparingTo("25000");
        assertThat(summary.categories())
                .extracting(ExpenseCategoryTotalRDto::category, ExpenseCategoryTotalRDto::count)
                .containsExactly(tuple(ExpenseCategory.TRANSPORT, 2L), tuple(ExpenseCategory.MEAL, 2L));
    }

    @Test
    void getSummary_periodBounds_accepts366DaysAndRejects367() {
        // Arrange
        when(expenseRepository.totalsBetween(any(), any())).thenReturn(List.of());

        // Act + Assert
        assertThat(sut.getSummary(TODAY.minusDays(365), TODAY).total()).isZero();
        assertThatThrownBy(() -> sut.getSummary(TODAY.minusDays(366), TODAY)).isInstanceOf(BusinessException.class);
        assertThatThrownBy(() -> sut.getSummary(TODAY, TODAY.minusDays(1))).isInstanceOf(BusinessException.class);
    }

    private static ExpenseWDto request(UUID locationId) {
        return new ExpenseWDto(
                new BigDecimal("15000"), ExpenseCategory.MEAL, ExpensePayment.CASH, locationId, "déjeuner", null);
    }

    private static Expense expense() {
        var content = new ExpenseDraft.Content(
                new BigDecimal("15000"), ExpenseCategory.MEAL, ExpensePayment.CASH, "déjeuner", null);
        return Expense.record("DEP-0001", new ExpenseDraft(TODAY, UUID.randomUUID(), "Hanta R.", content));
    }
}
