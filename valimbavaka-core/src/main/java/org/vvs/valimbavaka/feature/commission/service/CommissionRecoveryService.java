package org.vvs.valimbavaka.feature.commission.service;

import java.util.UUID;

import org.vvs.valimbavaka.feature.commission.dto.CommissionRDto;
import org.vvs.valimbavaka.shared.dto.PageQuery;
import org.vvs.valimbavaka.shared.dto.PageResponse;

/**
 * Commissions to recover (COM-08): validated by the administrator, so maybe already paid, then cancelled with their
 * sale or service. The application only reports them; the administrator decides with the seller.
 */
public interface CommissionRecoveryService {

    /** Commissions to recover of every seller, whatever their month, by seller then business day. */
    PageResponse<CommissionRDto> getToRecover(PageQuery query);

    /**
     * Declares a commission settled with the seller and traces it in the journal. 404 if it is unknown, 409 if there
     * is nothing to recover (not cancelled, never validated) or if it is already settled.
     */
    CommissionRDto settle(UUID commissionId);
}
