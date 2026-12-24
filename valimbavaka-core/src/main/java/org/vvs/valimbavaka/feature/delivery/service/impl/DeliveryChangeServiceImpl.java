package org.vvs.valimbavaka.feature.delivery.service.impl;

import java.util.UUID;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import org.vvs.valimbavaka.core.exception.ConflictException;
import org.vvs.valimbavaka.core.exception.NotFoundException;
import org.vvs.valimbavaka.feature.delivery.domain.DeliveryGoodsReturn;
import org.vvs.valimbavaka.feature.delivery.domain.DeliveryOrder;
import org.vvs.valimbavaka.feature.delivery.domain.DeliveryStatus;
import org.vvs.valimbavaka.feature.delivery.dto.DeliveryCancellationWDto;
import org.vvs.valimbavaka.feature.delivery.dto.DeliveryOrderRDto;
import org.vvs.valimbavaka.feature.delivery.dto.DeliveryOrderUpdateWDto;
import org.vvs.valimbavaka.feature.delivery.mapper.DeliveryMapper;
import org.vvs.valimbavaka.feature.delivery.repository.DeliveryOrderRepository;
import org.vvs.valimbavaka.feature.delivery.service.DeliveryChangeService;
import org.vvs.valimbavaka.feature.journal.domain.JournalAction;
import org.vvs.valimbavaka.feature.journal.service.JournalService;

@Service
@Transactional(readOnly = true)
public class DeliveryChangeServiceImpl implements DeliveryChangeService {

    private static final Logger log = LoggerFactory.getLogger(DeliveryChangeServiceImpl.class);

    private final DeliveryOrderRepository orderRepository;
    private final DeliveryMapper deliveryMapper;
    private final DeliveryOrderPolicy policy;
    private final DeliveryStops deliveryStops;
    private final DeliveryReturn deliveryReturn;
    private final DeliveryChangeLabels labels;
    private final JournalService journalService;

    DeliveryChangeServiceImpl(
            DeliveryOrderRepository orderRepository,
            DeliveryMapper deliveryMapper,
            DeliveryOrderPolicy policy,
            DeliveryStops deliveryStops,
            DeliveryReturn deliveryReturn,
            DeliveryChangeLabels labels,
            JournalService journalService) {
        this.orderRepository = orderRepository;
        this.deliveryMapper = deliveryMapper;
        this.policy = policy;
        this.deliveryStops = deliveryStops;
        this.deliveryReturn = deliveryReturn;
        this.labels = labels;
        this.journalService = journalService;
    }

    @Override
    @Transactional
    public DeliveryOrderRDto updateOrder(UUID orderId, DeliveryOrderUpdateWDto request) {
        var order = find(orderId);
        order.ensureCanChange();
        if (request.version() != null && request.version() != order.getVersion()) {
            throw new ConflictException("La commande a été modifiée entre-temps : rechargez-la puis recommencez.");
        }
        var change = policy.checkChange(order, request);
        var changes = labels.of(order, change);
        if (changes.isEmpty()) {
            return deliveryMapper.toRDto(order);
        }
        var stopNumber = order.changesRound(change)
                ? deliveryStops.next(change.driverId(), change.scheduledDate())
                : order.getStopNumber();
        order.change(change, stopNumber);
        var description = "Modification de la commande à livrer %s : %s (arrêt %d)"
                .formatted(order.getNumber(), String.join(", ", changes), stopNumber);
        journalService.record(JournalAction.UPDATE, DeliveryOrderServiceImpl.RESOURCE_TYPE, order.getId(), description);
        log.info("Commande à livrer {} modifiée", order.getNumber());
        orderRepository.flush();
        return deliveryMapper.toRDto(order);
    }

    @Override
    @Transactional
    public DeliveryOrderRDto cancelOrder(UUID orderId, DeliveryCancellationWDto request) {
        var order = find(orderId);
        order.getStatus().ensureCanMoveTo(DeliveryStatus.CANCELLED);
        var reason = request.reason().strip();
        var goods =
                Boolean.TRUE.equals(request.goodsLeft()) ? deliveryReturn.record(order) : DeliveryGoodsReturn.NOT_LEFT;
        order.cancel(reason, goods.transferId());
        var description = "Annulation de la commande à livrer %s : %s. Motif : %s"
                .formatted(order.getNumber(), goods.describe(order.getLines().size()), reason);
        journalService.record(JournalAction.CANCEL, DeliveryOrderServiceImpl.RESOURCE_TYPE, order.getId(), description);
        log.info("Commande à livrer {} annulée ({})", order.getNumber(), goods.extent());
        return deliveryMapper.toRDto(order);
    }

    private DeliveryOrder find(UUID orderId) {
        return orderRepository
                .findById(orderId)
                .orElseThrow(() -> new NotFoundException("La commande à livrer est introuvable."));
    }
}
