package org.vvs.valimbavaka.feature.inventory.service.impl;

import java.util.Collection;
import java.util.UUID;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import org.vvs.valimbavaka.core.exception.ConflictException;
import org.vvs.valimbavaka.feature.inventory.domain.InventoryLine;
import org.vvs.valimbavaka.feature.inventory.domain.InventoryStatus;
import org.vvs.valimbavaka.feature.inventory.repository.InventoryLineRepository;
import org.vvs.valimbavaka.feature.inventory.service.InventoryHoldService;

@Service
@Transactional(readOnly = true)
public class InventoryHoldServiceImpl implements InventoryHoldService {

    private final InventoryLineRepository lineRepository;

    public InventoryHoldServiceImpl(InventoryLineRepository lineRepository) {
        this.lineRepository = lineRepository;
    }

    @Override
    public void requireNotBeingCounted(UUID locationId, Collection<UUID> articleIds) {
        var held = lineRepository.findInSessions(locationId, InventoryStatus.IN_PROGRESS, articleIds);
        if (!held.isEmpty()) {
            var names = held.stream().map(InventoryLine::getArticleName).collect(Collectors.joining(", "));
            throw new ConflictException(
                    "Inventaire en cours : %s. Vente et avoir possibles après sa clôture ou son annulation."
                            .formatted(names));
        }
    }
}
