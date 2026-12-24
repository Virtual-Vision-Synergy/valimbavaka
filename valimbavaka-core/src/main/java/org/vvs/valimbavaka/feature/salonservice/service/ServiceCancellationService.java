package org.vvs.valimbavaka.feature.salonservice.service;

import java.util.UUID;

import org.vvs.valimbavaka.feature.salonservice.dto.ServiceRecordRDto;

/** Cancellation of a performed service by the administrator (SRV-05). */
public interface ServiceCancellationService {

    /**
     * Cancels the service in one transaction: its products are back in the salon stock, its commission is cancelled and
     * its money leaves the expected cash; the reason is kept in the journal. 404 if the service is unknown, 409 if it
     * is already cancelled or if its business day is closed.
     */
    ServiceRecordRDto cancelService(UUID serviceRecordId, String reason);
}
