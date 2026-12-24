package org.vvs.valimbavaka.feature.sale.service;

import org.vvs.valimbavaka.feature.sale.domain.SaleFilter;
import org.vvs.valimbavaka.feature.sale.dto.SaleDaySummaryRDto;

public interface SaleDaySummaryService {

    /**
     * Articles sold on one business day (today in Madagascar when the filter has no day), the most sold first, with
     * the sellers of that day; the articles given back that day on sales of earlier days are apart (VTE-12). Same
     * filters as {@link SaleQueryService#getSales}; the cancelled sales do not count.
     */
    SaleDaySummaryRDto getSummary(SaleFilter filter);
}
