package org.vvs.valimbavaka.feature.sale.service;

import java.util.Collection;
import java.util.Set;
import java.util.UUID;

import org.vvs.valimbavaka.feature.sale.domain.SaleFilter;
import org.vvs.valimbavaka.feature.sale.dto.SaleRDto;
import org.vvs.valimbavaka.feature.sale.dto.SaleSummaryRDto;
import org.vvs.valimbavaka.shared.dto.PageQuery;
import org.vvs.valimbavaka.shared.dto.PageResponse;

/** Reading of the recorded sales (VTE-07); recording stays in {@link SaleService}. */
public interface SaleQueryService {

    /**
     * Sales of one business day (today in Madagascar, Indian/Antananarivo, when the filter has no day), most recent
     * first, every status included (validated, cancelled, reversed). Every seller reads the
     * sales of her colleagues too (decision of 22/12/2026). Sort on {@code createdAt}, {@code number} or
     * {@code total}; any other field falls back to {@code createdAt}. The search term is not applied.
     */
    PageResponse<SaleSummaryRDto> getSales(PageQuery query, SaleFilter filter);

    /** One sale with its lines, whoever is credited with it; 404 if it is unknown. */
    SaleRDto getSaleById(UUID saleId);

    /** Those of the given sales that no longer count: cancelled, or reversed by a credit note (JR-10). */
    Set<UUID> findCancelledIds(Collection<UUID> saleIds);
}
