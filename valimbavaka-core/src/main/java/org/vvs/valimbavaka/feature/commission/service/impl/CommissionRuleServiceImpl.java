package org.vvs.valimbavaka.feature.commission.service.impl;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import org.vvs.valimbavaka.core.exception.BusinessException;
import org.vvs.valimbavaka.core.exception.ConflictException;
import org.vvs.valimbavaka.core.exception.NotFoundException;
import org.vvs.valimbavaka.feature.commission.domain.CommissionRule;
import org.vvs.valimbavaka.feature.commission.domain.CommissionRuleDetails;
import org.vvs.valimbavaka.feature.commission.dto.CommissionRuleRDto;
import org.vvs.valimbavaka.feature.commission.dto.CommissionRuleWDto;
import org.vvs.valimbavaka.feature.commission.mapper.CommissionRuleMapper;
import org.vvs.valimbavaka.feature.commission.repository.CommissionRuleRepository;
import org.vvs.valimbavaka.feature.commission.service.CommissionRuleService;
import org.vvs.valimbavaka.feature.journal.domain.JournalAction;
import org.vvs.valimbavaka.feature.journal.service.JournalService;
import org.vvs.valimbavaka.feature.referential.service.ReferentialService;
import org.vvs.valimbavaka.shared.dto.PageQuery;
import org.vvs.valimbavaka.shared.dto.PageResponse;
import org.vvs.valimbavaka.shared.dto.SortDirection;
import org.vvs.valimbavaka.shared.text.FrenchNumbers;

@Service
@Transactional(readOnly = true)
public class CommissionRuleServiceImpl implements CommissionRuleService {

    private static final Logger log = LoggerFactory.getLogger(CommissionRuleServiceImpl.class);

    private static final String RESOURCE_TYPE = "COMMISSION_RULE";
    private static final String NAME_ALREADY_USED = "Une règle de commission avec ce nom existe déjà.";
    private static final String CHANNEL_ALREADY_COVERED =
            "Ce canal de vente a déjà une règle de commission active : désactivez-la d'abord.";
    private static final String STALE_VERSION =
            "La règle a été modifiée entre-temps : rechargez la fiche puis réessayez.";
    private static final DateTimeFormatter JOURNAL_DATE = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final Set<String> SORT_FIELDS = Set.of("createdAt", "name", "rate");

    private final CommissionRuleRepository ruleRepository;
    private final CommissionRuleMapper ruleMapper;
    private final ReferentialService referentialService;
    private final JournalService journalService;
    private final CommissionRateHistory rateHistory;

    CommissionRuleServiceImpl(
            CommissionRuleRepository ruleRepository,
            CommissionRuleMapper ruleMapper,
            ReferentialService referentialService,
            JournalService journalService,
            CommissionRateHistory rateHistory) {
        this.ruleRepository = ruleRepository;
        this.ruleMapper = ruleMapper;
        this.referentialService = referentialService;
        this.journalService = journalService;
        this.rateHistory = rateHistory;
    }

    @Override
    public PageResponse<CommissionRuleRDto> getRules(
            PageQuery query, @Nullable UUID salesChannelId, @Nullable Boolean active) {
        var pageable = query.toPageable(SORT_FIELDS, "createdAt", SortDirection.DESC);
        var rules = ruleRepository.search(query.searchTerm(), salesChannelId, active, pageable);
        var since = rateHistory.inForceSince(rules.getContent());
        return PageResponse.from(rules.map(rule -> ruleMapper.toRDto(rule, since.get(rule.getId()))));
    }

    @Override
    public CommissionRuleRDto getRuleById(UUID ruleId) {
        return toRDto(findRule(ruleId));
    }

    @Override
    @Transactional
    public CommissionRuleRDto createRule(CommissionRuleWDto request) {
        var from = rateHistory.effectiveDate(request.effectiveFrom());
        requireActiveChannel(request.salesChannelId());
        if (ruleRepository.existsByNameIgnoreCase(request.name().strip())) {
            throw new ConflictException(NAME_ALREADY_USED);
        }
        requireNoOtherActiveRule(request.salesChannelId(), null);
        CommissionRule saved = ruleRepository.save(CommissionRule.create(toDetails(request)));
        rateHistory.applyRule(saved, from);
        String description = "Création de la règle de commission " + label(saved) + since(from);
        journalService.record(JournalAction.CREATE, RESOURCE_TYPE, saved.getId(), description);
        log.info("Règle de commission {} créée", saved.getId());
        return toRDto(saved);
    }

    @Override
    @Transactional
    public CommissionRuleRDto updateRule(UUID ruleId, CommissionRuleWDto request) {
        CommissionRule rule = findRule(ruleId);
        var from = rateHistory.effectiveDate(request.effectiveFrom());
        if (request.version() != null && request.version() != rule.getVersion()) {
            throw new ConflictException(STALE_VERSION);
        }
        if (!request.salesChannelId().equals(rule.getSalesChannelId())) {
            requireActiveChannel(request.salesChannelId());
        }
        if (ruleRepository.existsByNameIgnoreCaseAndIdNot(request.name().strip(), ruleId)) {
            throw new ConflictException(NAME_ALREADY_USED);
        }
        if (rule.isActive()) {
            requireNoOtherActiveRule(request.salesChannelId(), ruleId);
        }
        var previousChannelId = rule.getSalesChannelId();
        var updated = rule.update(toDetails(request));
        if (reschedule(rule, previousChannelId, from) || updated) {
            String description = "Modification de la règle de commission " + label(rule) + since(from);
            journalService.record(JournalAction.UPDATE, RESOURCE_TYPE, ruleId, description);
        }
        return toRDto(rule);
    }

    @Override
    @Transactional
    public CommissionRuleRDto setActive(UUID ruleId, boolean active) {
        CommissionRule rule = findRule(ruleId);
        if (rule.isActive() == active) {
            return toRDto(rule);
        }
        if (active) {
            requireNoOtherActiveRule(rule.getSalesChannelId(), ruleId);
            rule.activate();
            rateHistory.applyRule(rule, rateHistory.today());
        } else {
            rule.deactivate();
            rateHistory.withdrawRule(ruleId, rule.getSalesChannelId(), rateHistory.today());
        }
        String action = active ? "Activation" : "Désactivation";
        String description = action + " de la règle de commission " + label(rule);
        journalService.record(JournalAction.UPDATE, RESOURCE_TYPE, ruleId, description);
        log.info("Règle de commission {} {}", ruleId, active ? "activée" : "désactivée");
        return toRDto(rule);
    }

    /** Dates the new terms of an active rule; an inactive one governs nothing until its activation. */
    private boolean reschedule(CommissionRule rule, UUID previousChannelId, LocalDate from) {
        if (!rule.isActive()) {
            return false;
        }
        if (!previousChannelId.equals(rule.getSalesChannelId())) {
            rateHistory.withdrawRule(rule.getId(), previousChannelId, from);
        }
        return rateHistory.applyRule(rule, from);
    }

    private CommissionRuleRDto toRDto(CommissionRule rule) {
        var since = rateHistory.inForceSince(List.of(rule));
        return ruleMapper.toRDto(rule, since.get(rule.getId()));
    }

    private CommissionRule findRule(UUID ruleId) {
        return ruleRepository
                .findById(ruleId)
                .orElseThrow(() -> new NotFoundException("Règle de commission introuvable : " + ruleId));
    }

    private void requireActiveChannel(UUID salesChannelId) {
        if (!referentialService.isActiveSalesChannel(salesChannelId)) {
            throw new BusinessException("Canal de vente introuvable : " + salesChannelId);
        }
    }

    /** One active rule per channel: the rule {@code ruleId} itself (update, activation) does not count. */
    private void requireNoOtherActiveRule(UUID salesChannelId, @Nullable UUID ruleId) {
        var existing = ruleRepository.findBySalesChannelIdAndActiveTrue(salesChannelId);
        if (existing.isPresent() && !existing.get().getId().equals(ruleId)) {
            throw new ConflictException(CHANNEL_ALREADY_COVERED);
        }
    }

    private static String label(CommissionRule rule) {
        return rule.getName() + " (" + FrenchNumbers.number(rule.getRate()) + " %)";
    }

    /** Only a backdated change says so in the journal: it reaches the sales already made. */
    private String since(LocalDate from) {
        return from.isBefore(rateHistory.today()) ? ", à compter du " + from.format(JOURNAL_DATE) : "";
    }

    private static CommissionRuleDetails toDetails(CommissionRuleWDto request) {
        return new CommissionRuleDetails(request.name(), request.salesChannelId(), request.rate(), request.base());
    }
}
