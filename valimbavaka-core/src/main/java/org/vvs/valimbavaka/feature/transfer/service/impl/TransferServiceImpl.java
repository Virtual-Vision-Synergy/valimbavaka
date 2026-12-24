package org.vvs.valimbavaka.feature.transfer.service.impl;

import java.util.Collection;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import org.vvs.valimbavaka.core.exception.NotFoundException;
import org.vvs.valimbavaka.feature.stock.service.CountedStockGuard;
import org.vvs.valimbavaka.feature.transfer.domain.Transfer;
import org.vvs.valimbavaka.feature.transfer.domain.TransferCommand;
import org.vvs.valimbavaka.feature.transfer.domain.TransferLineCommand;
import org.vvs.valimbavaka.feature.transfer.domain.TransferOrigin;
import org.vvs.valimbavaka.feature.transfer.dto.StockReturnWDto;
import org.vvs.valimbavaka.feature.transfer.dto.TransferDetailRDto;
import org.vvs.valimbavaka.feature.transfer.dto.TransferLineWDto;
import org.vvs.valimbavaka.feature.transfer.dto.TransferRDto;
import org.vvs.valimbavaka.feature.transfer.dto.TransferSummaryRDto;
import org.vvs.valimbavaka.feature.transfer.dto.TransferWDto;
import org.vvs.valimbavaka.feature.transfer.mapper.TransferMapper;
import org.vvs.valimbavaka.feature.transfer.repository.TransferRepository;
import org.vvs.valimbavaka.feature.transfer.service.TransferService;
import org.vvs.valimbavaka.shared.dto.PageQuery;
import org.vvs.valimbavaka.shared.dto.PageResponse;
import org.vvs.valimbavaka.shared.dto.SortDirection;

@Service
@Transactional(readOnly = true)
public class TransferServiceImpl implements TransferService {

    private static final Logger log = LoggerFactory.getLogger(TransferServiceImpl.class);
    private static final Set<String> SORT_FIELDS = Set.of("createdAt", "number", "origin", "status");

    private final TransferRepository transferRepository;
    private final TransferMapper transferMapper;
    private final TransferPolicy policy;
    private final TransferLedger ledger;
    private final TransferHistory history;
    private final TransferSheet sheet;
    private final CountedStockGuard countedStockGuard;

    TransferServiceImpl(
            TransferRepository transferRepository,
            TransferMapper transferMapper,
            TransferPolicy policy,
            TransferLedger ledger,
            TransferHistory history,
            TransferSheet sheet,
            CountedStockGuard countedStockGuard) {
        this.transferRepository = transferRepository;
        this.transferMapper = transferMapper;
        this.policy = policy;
        this.ledger = ledger;
        this.history = history;
        this.sheet = sheet;
        this.countedStockGuard = countedStockGuard;
    }

    @Override
    @Transactional
    public TransferRDto record(TransferCommand command) {
        var route = policy.check(command);
        var transfer = transferRepository.save(Transfer.create(nextNumber(command.origin()), command));
        ledger.post(transfer, route);
        log.info("Transfert {} enregistré ({})", transfer.getNumber(), transfer.getStatus());
        return transferMapper.toRDto(transfer);
    }

    @Override
    @Transactional
    public List<TransferRDto> recordAll(List<TransferCommand> commands) {
        ledger.lock(commands);
        return commands.stream().map(this::record).toList();
    }

    @Override
    @Transactional
    public TransferRDto recordReturn(StockReturnWDto request) {
        countedStockGuard.requireStillOpen(
                List.of(request.fromLocationId(), request.toLocationId()), "enregistrez ce retour demain");
        var lines = toCommands(request.lines());
        return record(new TransferCommand(
                TransferOrigin.RETURN, request.fromLocationId(), request.toLocationId(), lines, request.note()));
    }

    @Override
    @Transactional
    public TransferRDto createTransfer(TransferWDto request) {
        countedStockGuard.requireStillOpen(
                List.of(request.fromLocationId(), request.toLocationId()), "enregistrez ce transfert demain");
        var lines = toCommands(request.lines());
        return record(new TransferCommand(
                TransferOrigin.MANUAL, request.fromLocationId(), request.toLocationId(), lines, request.note()));
    }

    @Override
    public PageResponse<TransferSummaryRDto> getTransfers(PageQuery query, @Nullable TransferOrigin origin) {
        var pageable = query.toPageable(SORT_FIELDS, "createdAt", SortDirection.DESC);
        return history.toRDtos(transferRepository.search(query.searchTerm(), origin, pageable));
    }

    @Override
    public TransferDetailRDto getTransfer(UUID transferId) {
        var transfer = transferRepository
                .findById(transferId)
                .orElseThrow(() -> new NotFoundException("Transfert introuvable : " + transferId));
        return sheet.toRDto(transfer);
    }

    @Override
    public List<TransferRDto> getTransfersByIds(Collection<UUID> ids) {
        if (ids.isEmpty()) {
            return List.of();
        }
        return transferRepository.findAllByIdIn(Set.copyOf(ids)).stream()
                .map(transferMapper::toRDto)
                .toList();
    }

    private static List<TransferLineCommand> toCommands(List<TransferLineWDto> lines) {
        return lines.stream()
                .map(line -> new TransferLineCommand(line.articleId(), line.quantity()))
                .toList();
    }

    private String nextNumber(TransferOrigin origin) {
        var next = origin == TransferOrigin.RETURN
                ? transferRepository.nextReturnNumber()
                : transferRepository.nextTransferNumber();
        return "%s-%04d".formatted(origin.numberPrefix(), next);
    }
}
