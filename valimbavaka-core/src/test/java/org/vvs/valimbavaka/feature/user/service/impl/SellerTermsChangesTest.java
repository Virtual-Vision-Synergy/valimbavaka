package org.vvs.valimbavaka.feature.user.service.impl;

import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

import java.math.BigDecimal;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;

import org.vvs.valimbavaka.feature.user.domain.SellerRateChangedEvent;
import org.vvs.valimbavaka.feature.user.domain.SellerTerms;

/** Le taux d'une vendeuse n'est daté que lorsqu'il change (COM-05). */
@ExtendWith(MockitoExtension.class)
class SellerTermsChangesTest {

    private static final UUID SELLER_ID = UUID.randomUUID();
    private static final UUID CHANNEL_ID = UUID.randomUUID();

    @Mock
    private ApplicationEventPublisher events;

    @InjectMocks
    private SellerTermsChanges sut;

    @Test
    void publishRate_newRate_publishesTheEvent() {
        // Act
        sut.publishRate(SELLER_ID, new BigDecimal("5.00"), new SellerTerms(CHANNEL_ID, new BigDecimal("8")));

        // Assert
        verify(events).publishEvent(new SellerRateChangedEvent(SELLER_ID, new BigDecimal("8")));
    }

    @Test
    void publishRate_sameRateWithAnotherScale_publishesNothing() {
        // Act
        sut.publishRate(SELLER_ID, new BigDecimal("5.00"), new SellerTerms(CHANNEL_ID, new BigDecimal("5")));

        // Assert
        verifyNoInteractions(events);
    }

    @Test
    void publishRate_accountNoLongerASeller_publishesNothing() {
        // Act : la fiche n'a plus de taux, les ventes passées gardent le leur
        sut.publishRate(SELLER_ID, new BigDecimal("5.00"), SellerTerms.NONE);

        // Assert
        verifyNoInteractions(events);
    }
}
