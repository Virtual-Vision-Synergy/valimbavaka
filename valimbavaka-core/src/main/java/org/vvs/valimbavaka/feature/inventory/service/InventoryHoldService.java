package org.vvs.valimbavaka.feature.inventory.service;

import java.util.Collection;
import java.util.UUID;

/** Sales held during an inventory: an article being counted neither leaves nor comes back through a sale. */
public interface InventoryHoldService {

    /**
     * 409 if one of the articles belongs to a session in progress in the location: the closing sets the stock to the
     * counted quantity, so a sale made in the meantime would be lost. An article outside the scope of the session, or
     * another location, is not held.
     */
    void requireNotBeingCounted(UUID locationId, Collection<UUID> articleIds);
}
