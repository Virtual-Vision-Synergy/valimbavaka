package org.vvs.valimbavaka.feature.expense.service.impl;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import org.vvs.valimbavaka.core.exception.NotFoundException;
import org.vvs.valimbavaka.feature.day.service.BusinessDayService;
import org.vvs.valimbavaka.feature.expense.domain.Expense;
import org.vvs.valimbavaka.feature.expense.domain.ExpenseFilter;
import org.vvs.valimbavaka.feature.expense.domain.ExpensePayment;
import org.vvs.valimbavaka.feature.expense.dto.ExpenseCategoryTotalRDto;
import org.vvs.valimbavaka.feature.expense.dto.ExpenseRDto;
import org.vvs.valimbavaka.feature.expense.dto.ExpenseSummaryRDto;
import org.vvs.valimbavaka.feature.expense.dto.ExpenseWDto;
import org.vvs.valimbavaka.feature.expense.mapper.ExpenseMapper;
import org.vvs.valimbavaka.feature.expense.repository.CashExpenseTotal;
import org.vvs.valimbavaka.feature.expense.repository.ExpenseRepository;
import org.vvs.valimbavaka.feature.expense.repository.ExpenseTotal;
import org.vvs.valimbavaka.feature.expense.service.ExpenseService;
import org.vvs.valimbavaka.feature.journal.domain.JournalAction;
import org.vvs.valimbavaka.feature.journal.service.JournalService;
import org.vvs.valimbavaka.shared.dto.PageQuery;
import org.vvs.valimbavaka.shared.dto.PageResponse;
import org.vvs.valimbavaka.shared.dto.SortDirection;
import org.vvs.valimbavaka.shared.text.FrenchNumbers;

@Service
@Transactional(readOnly = true)
public class ExpenseServiceImpl implements ExpenseService {

    static final String RESOURCE_TYPE = "EXPENSE";

    private static final Logger log = LoggerFactory.getLogger(ExpenseServiceImpl.class);
    private static final Set<String> SORT_FIELDS = Set.of("createdAt", "businessDate", "number", "amount");
    private static final Sort TIE_BREAK = Sort.by("id");

    private final ExpenseRepository expenseRepository;
    private final ExpenseMapper expenseMapper;
    private final ExpensePolicy policy;
    private final BusinessDayService businessDayService;
    private final JournalService journalService;
    private final Clock clock;

    ExpenseServiceImpl(
            ExpenseRepository expenseRepository,
            ExpenseMapper expenseMapper,
            ExpensePolicy policy,
            BusinessDayService businessDayService,
            JournalService journalService,
            Clock clock) {
        this.expenseRepository = expenseRepository;
        this.expenseMapper = expenseMapper;
        this.policy = policy;
        this.businessDayService = businessDayService;
        this.journalService = journalService;
        this.clock = clock;
    }

    @Override
    public PageResponse<ExpenseRDto> getExpenses(PageQuery query, ExpenseFilter filter) {
        policy.checkPeriod(filter.from(), filter.to());
        var requested = query.toPageable(SORT_FIELDS, "createdAt", SortDirection.DESC);
        // A stable order, so that two pages never overlap nor skip a line
        var sort = requested.getSort().and(TIE_BREAK);
        var pageable = PageRequest.of(requested.getPageNumber(), requested.getPageSize(), sort);
        var tills = policy.tills();
        return PageResponse.from(
                expenseRepository.search(filter, query.searchTerm(), pageable).map(expense -> toRDto(expense, tills)));
    }

    @Override
    public ExpenseSummaryRDto getSummary(LocalDate from, LocalDate to) {
        policy.checkPeriod(from, to);
        var totals = expenseRepository.totalsBetween(from, to);
        var cash = totals.stream()
                .filter(total -> total.paymentMethod() == ExpensePayment.CASH)
                .toList();
        return new ExpenseSummaryRDto(from, to, count(totals), sum(totals), sum(cash), byCategory(totals));
    }

    @Override
    @Transactional
    public ExpenseRDto recordExpense(ExpenseWDto request, @Nullable UUID requestKey) {
        var recorded = requestKey == null
                ? null
                : expenseRepository.findByRequestKey(requestKey).orElse(null);
        if (recorded != null) {
            log.info("Dépense {} déjà enregistrée par cette requête : renvoyée telle quelle", recorded.getNumber());
            return toRDto(recorded, policy.tills());
        }
        // The day is held first: a closing running at the same time waits, or this expense is refused
        var day = businessDayService.requireOpenDay();
        var draft = policy.draft(request, day.businessDate());
        var number = "DEP-%04d".formatted(expenseRepository.nextNumber());
        var expense = expenseRepository.save(Expense.record(number, draft).enteredBy(requestKey));
        journalService.record(
                JournalAction.CREATE,
                RESOURCE_TYPE,
                expense.getId(),
                "Dépense %s : %s".formatted(number, description(expense)));
        log.info("Dépense {} enregistrée", expense.getId());
        return toRDto(expense, policy.tills());
    }

    @Override
    @Transactional
    public ExpenseRDto cancelExpense(UUID expenseId, String reason) {
        var expense = expenseRepository
                .findByIdForUpdate(expenseId)
                .orElseThrow(() -> new NotFoundException("Dépense introuvable : " + expenseId));
        // 409 once the day is closed: the expected cash of that day is frozen
        businessDayService.lockOpenDay(expense.getBusinessDate());
        var motive = reason.strip();
        expense.cancel(motive, clock.instant());
        journalService.record(
                JournalAction.CANCEL,
                RESOURCE_TYPE,
                expense.getId(),
                "Dépense %s annulée (%s) : %s".formatted(expense.getNumber(), motive, description(expense)));
        log.info("Dépense {} annulée", expense.getId());
        return toRDto(expense, policy.tills());
    }

    @Override
    public Map<UUID, BigDecimal> getCashTotals(LocalDate day) {
        return expenseRepository.cashTotalsOn(day).stream()
                .collect(Collectors.toMap(CashExpenseTotal::stockLocationId, CashExpenseTotal::amount));
    }

    private ExpenseRDto toRDto(Expense expense, Map<UUID, String> tills) {
        return expenseMapper.toRDto(expense, tills.get(expense.getStockLocationId()));
    }

    /** E.g. {@code 15 000 Ar, Repas, Espèces, déjeuner de l'équipe}. */
    private static String description(Expense expense) {
        return "%s, %s, %s, %s"
                .formatted(
                        FrenchNumbers.ariary(expense.getAmount()),
                        expense.getCategory().label(),
                        expense.getPaymentMethod().label(),
                        expense.getReason());
    }

    private static List<ExpenseCategoryTotalRDto> byCategory(List<ExpenseTotal> totals) {
        return totals.stream().collect(Collectors.groupingBy(ExpenseTotal::category)).entrySet().stream()
                .map(entry ->
                        new ExpenseCategoryTotalRDto(entry.getKey(), count(entry.getValue()), sum(entry.getValue())))
                .sorted(Comparator.comparing(ExpenseCategoryTotalRDto::amount)
                        .reversed()
                        .thenComparing(ExpenseCategoryTotalRDto::category))
                .toList();
    }

    private static long count(List<ExpenseTotal> totals) {
        return totals.stream().mapToLong(ExpenseTotal::count).sum();
    }

    private static BigDecimal sum(List<ExpenseTotal> totals) {
        return totals.stream().map(ExpenseTotal::amount).reduce(BigDecimal.ZERO, BigDecimal::add);
    }
}
