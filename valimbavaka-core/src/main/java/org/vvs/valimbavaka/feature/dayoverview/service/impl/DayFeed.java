package org.vvs.valimbavaka.feature.dayoverview.service.impl;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import org.vvs.valimbavaka.feature.dayoverview.domain.DayFeedType;
import org.vvs.valimbavaka.feature.dayoverview.dto.DayFeedItemRDto;
import org.vvs.valimbavaka.feature.delivery.dto.DeliveryOrderRDto;
import org.vvs.valimbavaka.feature.sale.dto.SaleSummaryRDto;
import org.vvs.valimbavaka.feature.salonservice.dto.ServiceRecordRDto;

/** Builds the feed of the day: the operations of the three activities and the late orders, most recent first. */
final class DayFeed {

    private static final Comparator<DayFeedItemRDto> MOST_RECENT_FIRST =
            Comparator.comparing(DayFeedItemRDto::occurredAt).reversed();

    private DayFeed() {}

    static List<DayFeedItemRDto> merge(
            List<SaleSummaryRDto> sales,
            List<DeliveryOrderRDto> deliveries,
            List<ServiceRecordRDto> services,
            LocalDate today) {
        var items = new ArrayList<DayFeedItemRDto>();
        for (var sale : sales) {
            items.add(fromSale(sale));
        }
        for (var order : deliveries) {
            items.add(fromDelivery(order, today));
        }
        for (var performed : services) {
            items.add(fromService(performed));
        }
        return items;
    }

    /**
     * The {@code limit} items to show, most recent first. The late orders always have a place: they have not changed
     * for a day or more, so the operations of a busy day would push them out.
     */
    static List<DayFeedItemRDto> withLateOrders(
            List<DayFeedItemRDto> items, List<DeliveryOrderRDto> late, LocalDate today, int limit) {
        var lateItems = late.stream().map(order -> fromDelivery(order, today)).toList();
        var lateIds = late.stream().map(DeliveryOrderRDto::id).collect(Collectors.toSet());
        var others = items.stream()
                .filter(item -> !lateIds.contains(item.id()))
                .sorted(MOST_RECENT_FIRST)
                .limit((long) limit - lateItems.size());
        return Stream.concat(others, lateItems.stream())
                .sorted(MOST_RECENT_FIRST)
                .toList();
    }

    private static DayFeedItemRDto fromSale(SaleSummaryRDto sale) {
        return new DayFeedItemRDto(
                DayFeedType.SALE,
                sale.id(),
                sale.number(),
                sale.salesChannelLabel(),
                sale.total(),
                sale.status().name(),
                sale.sellerName(),
                sale.createdAt(),
                false);
    }

    private static DayFeedItemRDto fromDelivery(DeliveryOrderRDto order, LocalDate today) {
        return new DayFeedItemRDto(
                DayFeedType.DELIVERY,
                order.id(),
                order.number(),
                order.customerName(),
                order.amount(),
                order.status().name(),
                null,
                order.updatedAt(),
                order.scheduledDate().isBefore(today) && !order.status().isFinal());
    }

    private static DayFeedItemRDto fromService(ServiceRecordRDto performed) {
        return new DayFeedItemRDto(
                DayFeedType.SERVICE,
                performed.id(),
                performed.number(),
                performed.serviceName(),
                performed.price(),
                null,
                performed.sellerName(),
                performed.performedAt(),
                false);
    }
}
