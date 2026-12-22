package org.vvs.valimbavaka.feature.saledetail.service;

import java.util.UUID;

import org.vvs.valimbavaka.feature.saledetail.dto.SaleDetailRDto;

/** Detail of a sale (VTE-09): read only, assembled from the sale, its invoice and its commission. */
public interface SaleDetailService {

    /**
     * Detail of a sale. Every seller reads the sales of her colleagues, without their commission ({@code null}): she
     * only sees the commissions she earns herself; the administrator reads everything.
     *
     * @throws org.vvs.valimbavaka.core.exception.NotFoundException if the sale is unknown
     */
    SaleDetailRDto getDetail(UUID saleId);
}
