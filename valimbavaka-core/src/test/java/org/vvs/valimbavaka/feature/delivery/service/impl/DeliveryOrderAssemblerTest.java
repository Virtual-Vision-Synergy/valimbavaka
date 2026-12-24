package org.vvs.valimbavaka.feature.delivery.service.impl;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;

import org.vvs.valimbavaka.feature.article.dto.ArticleRDto;
import org.vvs.valimbavaka.feature.article.service.ArticleService;
import org.vvs.valimbavaka.feature.delivery.domain.DeliveryOrder;
import org.vvs.valimbavaka.feature.delivery.domain.DeliveryOrderLine;
import org.vvs.valimbavaka.feature.delivery.mapper.DeliveryMapper;
import org.vvs.valimbavaka.feature.sale.service.SaleQueryService;

@ExtendWith(MockitoExtension.class)
class DeliveryOrderAssemblerTest {

    private static final UUID SOAP_ID = UUID.randomUUID();
    private static final UUID KEPT_SALE = UUID.randomUUID();
    private static final UUID CREDITED_SALE = UUID.randomUUID();
    private static final Map<UUID, String> NAMES = Map.of(SOAP_ID, "Savon noir");

    @Mock
    private DeliveryMapper deliveryMapper;

    @Mock
    private ArticleService articleService;

    @Mock
    private SaleQueryService saleQueryService;

    private DeliveryOrderAssembler sut;

    @BeforeEach
    void setUp() {
        sut = new DeliveryOrderAssembler(deliveryMapper, articleService, saleQueryService);
        var soap = mock(ArticleRDto.class);
        when(soap.id()).thenReturn(SOAP_ID);
        when(soap.name()).thenReturn("Savon noir");
        when(articleService.getArticlesByIds(Set.of(SOAP_ID))).thenReturn(List.of(soap));
    }

    @Test
    void toRDtos_oneSaleCredited_marksOnlyItsOrderAndReadsNamesOnce() {
        // Arrange
        var kept = order(KEPT_SALE);
        var credited = order(CREDITED_SALE);
        when(saleQueryService.findCancelledIds(Set.of(KEPT_SALE, CREDITED_SALE)))
                .thenReturn(Set.of(CREDITED_SALE));

        // Act
        sut.toRDtos(new PageImpl<>(List.of(kept, credited)));

        // Assert
        verify(deliveryMapper).toRDto(kept, false, NAMES);
        verify(deliveryMapper).toRDto(credited, true, NAMES);
        verify(articleService, times(1)).getArticlesByIds(any());
    }

    @Test
    void toRDto_orderNotDelivered_hasNoCancelledSale() {
        // Arrange
        var order = order(null);
        when(saleQueryService.findCancelledIds(Set.of())).thenReturn(Set.of());

        // Act
        sut.toRDto(order);

        // Assert
        verify(deliveryMapper).toRDto(eq(order), eq(false), eq(NAMES));
    }

    private static DeliveryOrder order(UUID saleId) {
        var line = mock(DeliveryOrderLine.class);
        when(line.getArticleId()).thenReturn(SOAP_ID);
        var order = mock(DeliveryOrder.class);
        when(order.getSaleId()).thenReturn(saleId);
        when(order.getLines()).thenReturn(List.of(line));
        return order;
    }
}
