package org.vvs.valimbavaka.feature.delivery.mapper;

import java.util.Map;
import java.util.UUID;

import org.mapstruct.Context;
import org.mapstruct.InjectionStrategy;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingConstants;
import org.mapstruct.Named;
import org.mapstruct.ReportingPolicy;

import org.vvs.valimbavaka.feature.delivery.domain.DeliveryOrder;
import org.vvs.valimbavaka.feature.delivery.domain.DeliveryOrderLine;
import org.vvs.valimbavaka.feature.delivery.dto.DeliveryDriverRDto;
import org.vvs.valimbavaka.feature.delivery.dto.DeliveryEventRDto;
import org.vvs.valimbavaka.feature.delivery.dto.DeliveryOrderLineRDto;
import org.vvs.valimbavaka.feature.delivery.dto.DeliveryOrderRDto;
import org.vvs.valimbavaka.feature.journal.dto.JournalEntryRDto;
import org.vvs.valimbavaka.feature.user.dto.UserRDto;

@Mapper(
        componentModel = MappingConstants.ComponentModel.SPRING,
        unmappedTargetPolicy = ReportingPolicy.ERROR,
        injectionStrategy = InjectionStrategy.CONSTRUCTOR)
public interface DeliveryMapper {

    /**
     * @param saleCancelled the sale of the order was cancelled or credited after the delivery
     * @param articleNames names of the articles of the lines, by article
     */
    DeliveryOrderRDto toRDto(DeliveryOrder order, boolean saleCancelled, @Context Map<UUID, String> articleNames);

    @Mapping(target = "articleName", source = "articleId", qualifiedByName = "articleName")
    DeliveryOrderLineRDto toLineRDto(DeliveryOrderLine line, @Context Map<UUID, String> articleNames);

    @Named("articleName")
    default String toArticleName(UUID articleId, @Context Map<UUID, String> articleNames) {
        return articleNames.getOrDefault(articleId, "—");
    }

    DeliveryDriverRDto toDriverRDto(UserRDto user);

    /** A journal line of the order as a step of its history (LIV-06). */
    DeliveryEventRDto toEventRDto(JournalEntryRDto entry);
}
