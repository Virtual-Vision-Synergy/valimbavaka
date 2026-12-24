package org.vvs.valimbavaka.feature.articleoverview.service;

import java.util.UUID;

import org.vvs.valimbavaka.feature.articleoverview.dto.ArticleOverviewRDto;
import org.vvs.valimbavaka.feature.stock.dto.StockMovementRDto;
import org.vvs.valimbavaka.shared.dto.PageQuery;
import org.vvs.valimbavaka.shared.dto.PageResponse;

/** Article sheet at 360° (ART-06): read only, assembled from the article, stock, promotion and production. */
public interface ArticleOverviewService {

    /**
     * Sheet of an active or deactivated article; 404 if the article is unknown.
     *
     * @throws org.vvs.valimbavaka.core.exception.NotFoundException if the article is unknown
     */
    ArticleOverviewRDto getOverview(UUID articleId);

    /**
     * Every stock movement of the article, most recent first, page by page (SYS-15); same access as the sheet.
     *
     * @throws org.vvs.valimbavaka.core.exception.NotFoundException if the article is unknown
     */
    PageResponse<StockMovementRDto> getMovements(UUID articleId, PageQuery query);
}
