package org.vvs.valimbavaka.feature.delivery.service.impl;

import java.time.Instant;
import java.time.LocalDate;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import org.vvs.valimbavaka.feature.delivery.domain.DeliveryStatus;
import org.vvs.valimbavaka.feature.delivery.dto.DeliveryOrderRDto;
import org.vvs.valimbavaka.feature.delivery.repository.DeliveryOrderRepository;
import org.vvs.valimbavaka.feature.delivery.repository.DeliveryStatusCount;
import org.vvs.valimbavaka.feature.delivery.service.DeliveryDayService;

@Service
@Transactional(readOnly = true)
public class DeliveryDayServiceImpl implements DeliveryDayService {

    private static final Set<DeliveryStatus> PENDING = Set.of(DeliveryStatus.TO_PREPARE, DeliveryStatus.ON_ROUND);

    private final DeliveryOrderRepository orderRepository;
    private final DeliveryOrderAssembler orderAssembler;

    DeliveryDayServiceImpl(DeliveryOrderRepository orderRepository, DeliveryOrderAssembler orderAssembler) {
        this.orderRepository = orderRepository;
        this.orderAssembler = orderAssembler;
    }

    @Override
    public Map<DeliveryStatus, Long> countByStatus(LocalDate date) {
        var counts = new EnumMap<DeliveryStatus, Long>(DeliveryStatus.class);
        for (var status : DeliveryStatus.values()) {
            counts.put(status, 0L);
        }
        for (DeliveryStatusCount count : orderRepository.countByStatus(date, startOf(date))) {
            counts.put(count.status(), count.total());
        }
        return counts;
    }

    @Override
    public List<DeliveryOrderRDto> getRecentOrders(LocalDate date, int limit) {
        var pageable = PageRequest.of(0, limit, Sort.by(Sort.Direction.DESC, "updatedAt"));
        var orders = orderRepository.findRound(null, date, startOf(date), pageable);
        return orderAssembler.toRDtos(orders).getContent();
    }

    @Override
    public List<DeliveryOrderRDto> getLateOrders(LocalDate date, int limit) {
        var pageable = PageRequest.of(0, limit, Sort.by("scheduledDate", "number"));
        var orders = orderRepository.findByScheduledDateBeforeAndStatusIn(date, PENDING, pageable);
        return orderAssembler.toRDtos(orders).getContent();
    }

    private static Instant startOf(LocalDate date) {
        return date.atStartOfDay(DeliveryOrderPolicy.BUSINESS_ZONE).toInstant();
    }
}
