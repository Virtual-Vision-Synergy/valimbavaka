package org.vvs.valimbavaka.feature.withdrawal.service.impl;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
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
import org.vvs.valimbavaka.feature.day.domain.DayStatus;
import org.vvs.valimbavaka.feature.day.service.BusinessDayService;
import org.vvs.valimbavaka.feature.journal.domain.JournalAction;
import org.vvs.valimbavaka.feature.journal.service.JournalService;
import org.vvs.valimbavaka.feature.withdrawal.domain.Withdrawal;
import org.vvs.valimbavaka.feature.withdrawal.domain.WithdrawalFilter;
import org.vvs.valimbavaka.feature.withdrawal.domain.WithdrawalStatus;
import org.vvs.valimbavaka.feature.withdrawal.dto.WithdrawalRDto;
import org.vvs.valimbavaka.feature.withdrawal.dto.WithdrawalSummaryRDto;
import org.vvs.valimbavaka.feature.withdrawal.dto.WithdrawalWDto;
import org.vvs.valimbavaka.feature.withdrawal.mapper.WithdrawalMapper;
import org.vvs.valimbavaka.feature.withdrawal.repository.WithdrawalRepository;
import org.vvs.valimbavaka.feature.withdrawal.repository.WithdrawalTotal;
import org.vvs.valimbavaka.feature.withdrawal.service.WithdrawalService;
import org.vvs.valimbavaka.shared.dto.PageQuery;
import org.vvs.valimbavaka.shared.dto.PageResponse;
import org.vvs.valimbavaka.shared.dto.SortDirection;
import org.vvs.valimbavaka.shared.text.FrenchNumbers;

@Service
@Transactional(readOnly = true)
public class WithdrawalServiceImpl implements WithdrawalService {

    static final String RESOURCE_TYPE = "WITHDRAWAL";

    private static final Logger log = LoggerFactory.getLogger(WithdrawalServiceImpl.class);
    private static final Set<String> SORT_FIELDS = Set.of("createdAt", "businessDate", "number", "amount");
    private static final Sort TIE_BREAK = Sort.by("id");

    private final WithdrawalRepository withdrawalRepository;
    private final WithdrawalMapper withdrawalMapper;
    private final WithdrawalPolicy policy;
    private final BusinessDayService businessDayService;
    private final JournalService journalService;
    private final Clock clock;

    WithdrawalServiceImpl(
            WithdrawalRepository withdrawalRepository,
            WithdrawalMapper withdrawalMapper,
            WithdrawalPolicy policy,
            BusinessDayService businessDayService,
            JournalService journalService,
            Clock clock) {
        this.withdrawalRepository = withdrawalRepository;
        this.withdrawalMapper = withdrawalMapper;
        this.policy = policy;
        this.businessDayService = businessDayService;
        this.journalService = journalService;
        this.clock = clock;
    }

    @Override
    public PageResponse<WithdrawalRDto> getWithdrawals(PageQuery query, WithdrawalFilter filter) {
        policy.checkPeriod(filter.from(), filter.to());
        var requested = query.toPageable(SORT_FIELDS, "createdAt", SortDirection.DESC);
        // A stable order, so that two pages never overlap nor skip a line
        var sort = requested.getSort().and(TIE_BREAK);
        var pageable = PageRequest.of(requested.getPageNumber(), requested.getPageSize(), sort);
        var tills = policy.tills();
        return PageResponse.from(withdrawalRepository
                .search(filter, query.searchTerm(), pageable)
                .map(withdrawal -> toRDto(withdrawal, tills)));
    }

    @Override
    public WithdrawalSummaryRDto getSummary(LocalDate from, LocalDate to) {
        policy.checkPeriod(from, to);
        var totals = withdrawalRepository.totalsBetween(from, to);
        var pending = withdrawalRepository.findByStatus(WithdrawalStatus.PREPARED);
        return new WithdrawalSummaryRDto(
                from,
                to,
                totals.stream().mapToLong(WithdrawalTotal::count).sum(),
                totals.stream().map(WithdrawalTotal::amount).reduce(BigDecimal.ZERO, BigDecimal::add),
                pending.size(),
                pending.stream().map(Withdrawal::getAmount).reduce(BigDecimal.ZERO, BigDecimal::add));
    }

    @Override
    @Transactional
    public WithdrawalRDto recordWithdrawal(WithdrawalWDto request, @Nullable UUID requestKey) {
        var recorded = requestKey == null
                ? null
                : withdrawalRepository.findByRequestKey(requestKey).orElse(null);
        if (recorded != null) {
            log.info("Décaissement {} déjà enregistré par cette requête : renvoyé tel quel", recorded.getNumber());
            return toRDto(recorded, policy.tills());
        }
        // The day is held first: a closing running at the same time waits, or this withdrawal is refused
        var day = businessDayService.requireOpenDay();
        var draft = policy.draft(request, day.businessDate());
        var number = "DEC-%04d".formatted(withdrawalRepository.nextNumber());
        var withdrawal =
                withdrawalRepository.save(Withdrawal.record(number, draft).enteredBy(requestKey));
        journalService.record(
                JournalAction.CREATE,
                RESOURCE_TYPE,
                withdrawal.getId(),
                "Décaissement %s : %s".formatted(number, description(withdrawal)));
        log.info("Décaissement {} enregistré", withdrawal.getId());
        return toRDto(withdrawal, policy.tills());
    }

    @Override
    @Transactional
    public WithdrawalRDto cancelWithdrawal(UUID withdrawalId, String reason) {
        var withdrawal = withdrawalRepository
                .findByIdForUpdate(withdrawalId)
                .orElseThrow(() -> new NotFoundException("Décaissement introuvable : " + withdrawalId));
        var returnedOn = returnDay(withdrawal);
        var motive = reason.strip();
        var cash = withdrawal.getStatus() == WithdrawalStatus.PREPARED
                ? FrenchNumbers.ariary(withdrawal.getAmount()) + " de retour en caisse"
                : description(withdrawal);
        withdrawal.cancel(motive, clock.instant(), returnedOn);
        journalService.record(
                JournalAction.CANCEL,
                RESOURCE_TYPE,
                withdrawal.getId(),
                "Décaissement %s annulé (%s) : %s".formatted(withdrawal.getNumber(), motive, cash));
        log.info("Décaissement {} annulé", withdrawal.getId());
        return toRDto(withdrawal, policy.tills());
    }

    /**
     * 409 once the day is closed: the expected cash of that day is frozen. Except for cash still prepared (DEP-04): it
     * goes back to the till of today, which must be open.
     */
    private @Nullable LocalDate returnDay(Withdrawal withdrawal) {
        var day = businessDayService.findDay(withdrawal.getBusinessDate());
        if (withdrawal.getStatus() == WithdrawalStatus.PREPARED && day != null && day.status() == DayStatus.CLOSED) {
            return businessDayService.requireOpenDay().businessDate();
        }
        businessDayService.lockOpenDay(withdrawal.getBusinessDate());
        return null;
    }

    @Override
    public Map<UUID, BigDecimal> getCashTotals(LocalDate day) {
        return withdrawalRepository.directTotals(day).stream()
                .collect(Collectors.toMap(WithdrawalTotal::stockLocationId, WithdrawalTotal::amount));
    }

    private WithdrawalRDto toRDto(Withdrawal withdrawal, Map<UUID, String> tills) {
        return withdrawalMapper.toRDto(withdrawal, tills.get(withdrawal.getStockLocationId()));
    }

    /** E.g. {@code 500 000 Ar remis à Miora, dépôt à la banque}. */
    private static String description(Withdrawal withdrawal) {
        var reason = withdrawal.getReason();
        return "%s remis à %s%s"
                .formatted(
                        FrenchNumbers.ariary(withdrawal.getAmount()),
                        withdrawal.getBeneficiary(),
                        reason == null ? "" : ", " + reason);
    }
}
