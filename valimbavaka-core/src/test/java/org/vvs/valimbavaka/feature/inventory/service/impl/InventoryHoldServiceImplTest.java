package org.vvs.valimbavaka.feature.inventory.service.impl;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.vvs.valimbavaka.core.exception.ConflictException;
import org.vvs.valimbavaka.feature.inventory.domain.InventoryArticle;
import org.vvs.valimbavaka.feature.inventory.domain.InventoryLine;
import org.vvs.valimbavaka.feature.inventory.domain.InventoryStatus;
import org.vvs.valimbavaka.feature.inventory.repository.InventoryLineRepository;

@ExtendWith(MockitoExtension.class)
class InventoryHoldServiceImplTest {

    private static final UUID STORE = UUID.randomUUID();
    private static final UUID SOAP = UUID.randomUUID();

    @Mock
    private InventoryLineRepository lineRepository;

    @InjectMocks
    private InventoryHoldServiceImpl sut;

    @Test
    void requireNotBeingCounted_articleInASessionInProgress_throwsConflictNamingTheArticle() {
        // Arrange
        var line = InventoryLine.toCount(
                UUID.randomUUID(), new InventoryArticle(SOAP, "ART-0031", "Savon coco", "3210000000031"));
        when(lineRepository.findInSessions(STORE, InventoryStatus.IN_PROGRESS, List.of(SOAP)))
                .thenReturn(List.of(line));

        // Act + Assert
        assertThatThrownBy(() -> sut.requireNotBeingCounted(STORE, List.of(SOAP)))
                .isInstanceOf(ConflictException.class)
                .hasMessage("Inventaire en cours : Savon coco. "
                        + "Vente et avoir possibles après sa clôture ou son annulation.");
    }

    @Test
    void requireNotBeingCounted_noSessionOnTheArticle_letsTheSaleGo() {
        // Arrange
        when(lineRepository.findInSessions(STORE, InventoryStatus.IN_PROGRESS, List.of(SOAP)))
                .thenReturn(List.of());

        // Act + Assert
        assertThatCode(() -> sut.requireNotBeingCounted(STORE, List.of(SOAP))).doesNotThrowAnyException();
    }
}
