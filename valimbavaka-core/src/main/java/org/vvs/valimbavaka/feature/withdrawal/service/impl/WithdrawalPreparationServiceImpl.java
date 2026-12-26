package org.vvs.valimbavaka.feature.withdrawal.service.impl;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import org.vvs.valimbavaka.core.exception.BusinessException;
import org.vvs.valimbavaka.core.exception.ConflictException;
import org.vvs.valimbavaka.core.exception.NotFoundException;
import org.vvs.valimbavaka.feature.journal.domain.JournalAction;
import org.vvs.valimbavaka.feature.journal.service.JournalService;
import org.vvs.valimbavaka.feature.withdrawal.domain.Withdrawal;
import org.vvs.valimbavaka.feature.withdrawal.domain.WithdrawalReceipt;
import org.vvs.valimbavaka.feature.withdrawal.dto.WithdrawalConfirmationWDto;
import org.vvs.valimbavaka.feature.withdrawal.dto.WithdrawalCorrectionWDto;
import org.vvs.valimbavaka.feature.withdrawal.dto.WithdrawalPreparationRDto;
import org.vvs.valimbavaka.feature.withdrawal.dto.WithdrawalRDto;
import org.vvs.valimbavaka.feature.withdrawal.dto.WithdrawalWDto;
import org.vvs.valimbavaka.feature.withdrawal.mapper.WithdrawalMapper;
import org.vvs.valimbavaka.feature.withdrawal.repository.WithdrawalRepository;
import org.vvs.valimbavaka.feature.withdrawal.repository.WithdrawalTotal;
import org.vvs.valimbavaka.feature.withdrawal.service.HandOverGapRecorder;
import org.vvs.valimbavaka.feature.withdrawal.service.HandOverGapRecorder.HandOverGap;
import org.vvs.valimbavaka.feature.withdrawal.service.WithdrawalPreparationService;
import org.vvs.valimbavaka.shared.text.FrenchNumbers;

@Service
@Transactional(readOnly = true)
public class WithdrawalPreparationServiceImpl implements WithdrawalPreparationService {

    /** The administrator changes it when someone else takes the cash. */
    private static final String OWNER = "Le chef";

    private static final Logger log = LoggerFactory.getLogger(WithdrawalPreparationServiceImpl.class);

    private final WithdrawalRepository withdrawalRepository;
    private final WithdrawalMapper withdrawalMapper;
    private final WithdrawalPolicy policy;
    private final HandOverGapRecorder gapRecorder;
    private final JournalService journalService;
    private final Clock clock;

    WithdrawalPreparationServiceImpl(
            WithdrawalRepository withdrawalRepository,
            WithdrawalMapper withdrawalMapper,
            WithdrawalPolicy policy,
            HandOverGapRecorder gapRecorder,
            JournalService journalService,
            Clock clock) {
        this.withdrawalRepository = withdrawalRepository;
        this.withdrawalMapper = withdrawalMapper;
        this.policy = policy;
        this.gapRecorder = gapRecorder;
        this.journalService = journalService;
        this.clock = clock;
    }

    @Override
    @Transactional
    public void prepare(LocalDate businessDate, UUID stockLocationId, BigDecimal amount) {
        if (getPreparations(businessDate).containsKey(stockLocationId)) {
            throw new ConflictException("Un décaissement est déjà préparé pour cette caisse.");
        }
        var draft = policy.draft(new WithdrawalWDto(amount, stockLocationId, OWNER, null), businessDate);
        var number = "DEC-%04d".formatted(withdrawalRepository.nextNumber());
        var withdrawal = withdrawalRepository.save(Withdrawal.prepare(number, draft, clock.instant()));
        trace(
                JournalAction.CREATE,
                withdrawal,
                "Décaissement %s préparé : %s à remettre".formatted(number, FrenchNumbers.ariary(amount)));
        log.info("Décaissement {} préparé", withdrawal.getId());
    }

    @Override
    @Transactional
    public WithdrawalRDto confirm(UUID withdrawalId, WithdrawalConfirmationWDto request) {
        var withdrawal = lock(withdrawalId);
        var received = request.received();
        var beneficiary = request.beneficiary().strip();
        withdrawal.confirm(new WithdrawalReceipt(received, beneficiary, policy.authorName(), clock.instant()));
        if (received.compareTo(withdrawal.getAmount()) != 0) {
            gapRecorder.record(gapOf(withdrawal, received));
        }
        trace(
                JournalAction.UPDATE,
                withdrawal,
                "Décaissement %s effectué : %s reçus par %s, %s préparés par %s"
                        .formatted(
                                withdrawal.getNumber(),
                                FrenchNumbers.ariary(received),
                                beneficiary,
                                FrenchNumbers.ariary(withdrawal.getAmount()),
                                withdrawal.getRecordedByName()));
        log.info("Décaissement {} confirmé", withdrawal.getId());
        return toRDto(withdrawal);
    }

    @Override
    @Transactional
    public WithdrawalRDto correct(UUID withdrawalId, WithdrawalCorrectionWDto request) {
        var withdrawal = lock(withdrawalId);
        var before = withdrawal.getReceivedAmount();
        var received = request.received();
        var motive = request.reason().strip();
        withdrawal.correctReceived(received);
        if (before == null || received.compareTo(before) == 0) {
            throw new BusinessException("Ce montant est déjà celui qui est enregistré.");
        }
        gapRecorder.correct(gapOf(withdrawal, received), motive);
        trace(
                JournalAction.UPDATE,
                withdrawal,
                "Décaissement %s corrigé : %s reçus au lieu de %s (%s)"
                        .formatted(
                                withdrawal.getNumber(),
                                FrenchNumbers.ariary(received),
                                FrenchNumbers.ariary(before),
                                motive));
        log.info("Décaissement {} corrigé", withdrawal.getId());
        return toRDto(withdrawal);
    }

    @Override
    public Map<UUID, WithdrawalPreparationRDto> getPreparations(LocalDate day) {
        // One prepared, cancelled after the lock, never meets another one: its day is closed
        return withdrawalRepository.preparedOn(day).stream()
                .collect(Collectors.toMap(Withdrawal::getStockLocationId, withdrawalMapper::toPreparation));
    }

    @Override
    public Map<UUID, BigDecimal> getReturnedTotals(LocalDate day) {
        return withdrawalRepository.returnedTotals(day).stream()
                .collect(Collectors.toMap(WithdrawalTotal::stockLocationId, WithdrawalTotal::amount));
    }

    private Withdrawal lock(UUID withdrawalId) {
        return withdrawalRepository
                .findByIdForUpdate(withdrawalId)
                .orElseThrow(() -> new NotFoundException("Décaissement introuvable : " + withdrawalId));
    }

    private WithdrawalRDto toRDto(Withdrawal withdrawal) {
        return withdrawalMapper.toRDto(withdrawal, policy.tills().get(withdrawal.getStockLocationId()));
    }

    private static HandOverGap gapOf(Withdrawal withdrawal, BigDecimal received) {
        return new HandOverGap(
                withdrawal.getId(),
                withdrawal.getNumber(),
                withdrawal.getBusinessDate(),
                withdrawal.getStockLocationId(),
                withdrawal.getAmount(),
                received,
                withdrawal.getCreatedBy());
    }

    private void trace(JournalAction action, Withdrawal withdrawal, String description) {
        journalService.record(action, WithdrawalServiceImpl.RESOURCE_TYPE, withdrawal.getId(), description);
    }
}
