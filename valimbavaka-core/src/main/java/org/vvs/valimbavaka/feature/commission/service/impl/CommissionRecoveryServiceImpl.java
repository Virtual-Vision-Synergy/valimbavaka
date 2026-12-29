package org.vvs.valimbavaka.feature.commission.service.impl;

import java.time.Clock;
import java.time.Instant;
import java.util.UUID;

import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import org.vvs.valimbavaka.core.exception.ConflictException;
import org.vvs.valimbavaka.core.exception.NotFoundException;
import org.vvs.valimbavaka.feature.commission.dto.CommissionRDto;
import org.vvs.valimbavaka.feature.commission.mapper.CommissionMapper;
import org.vvs.valimbavaka.feature.commission.repository.CommissionRepository;
import org.vvs.valimbavaka.feature.commission.service.CommissionRecoveryService;
import org.vvs.valimbavaka.feature.journal.domain.JournalAction;
import org.vvs.valimbavaka.feature.journal.service.JournalService;
import org.vvs.valimbavaka.shared.dto.PageQuery;
import org.vvs.valimbavaka.shared.dto.PageResponse;
import org.vvs.valimbavaka.shared.text.FrenchNumbers;

@Service
@Transactional(readOnly = true)
public class CommissionRecoveryServiceImpl implements CommissionRecoveryService {

    private final CommissionRepository commissionRepository;
    private final CommissionMapper commissionMapper;
    private final JournalService journalService;
    private final Clock clock;

    public CommissionRecoveryServiceImpl(
            CommissionRepository commissionRepository,
            CommissionMapper commissionMapper,
            JournalService journalService,
            Clock clock) {
        this.commissionRepository = commissionRepository;
        this.commissionMapper = commissionMapper;
        this.journalService = journalService;
        this.clock = clock;
    }

    @Override
    public PageResponse<CommissionRDto> getToRecover(PageQuery query) {
        var pageable = PageRequest.of(query.page() - 1, query.size());
        return PageResponse.from(commissionRepository.searchToRecover(pageable).map(commissionMapper::toRDto));
    }

    @Override
    @Transactional
    public CommissionRDto settle(UUID commissionId) {
        var commission = commissionRepository
                .findById(commissionId)
                .orElseThrow(() -> new NotFoundException("La commission est introuvable."));
        if (!commission.isToRecover()) {
            throw new ConflictException("Cette commission n'est pas à récupérer, ou elle est déjà réglée.");
        }
        commission.settle(Instant.now(clock));
        var description = "Commission à récupérer réglée : %s · %s, %s"
                .formatted(
                        commission.getSourceNumber(),
                        commission.getSellerName(),
                        FrenchNumbers.ariary(commission.getAmount()));
        journalService.record(
                JournalAction.UPDATE, CommissionServiceImpl.RESOURCE_TYPE, commission.getId(), description);
        return commissionMapper.toRDto(commission);
    }
}
