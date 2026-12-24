package org.vvs.valimbavaka.feature.dayclosing.service;

import java.util.UUID;

import org.vvs.valimbavaka.feature.dayclosing.dto.ClosingGapEntryRDto;
import org.vvs.valimbavaka.feature.dayclosing.dto.ClosingGapFilter;
import org.vvs.valimbavaka.feature.dayclosing.dto.ClosingGapReviewWDto;
import org.vvs.valimbavaka.shared.dto.PageQuery;
import org.vvs.valimbavaka.shared.dto.PageResponse;

/** Gaps of the closings, for the administrator who decides what each of them was (JR-09). */
public interface ClosingGapReviewService {

    /** Most recent day first; 422 if the period ends before it starts. */
    PageResponse<ClosingGapEntryRDto> getGaps(PageQuery query, ClosingGapFilter filter);

    /**
     * Saves the decision, a new one replacing it, and traces it in the journal. The stock and the cash do not change:
     * the lock already brought them to what was counted. 404 if the gap is unknown, 422 without reason for an article.
     */
    ClosingGapEntryRDto review(UUID gapId, ClosingGapReviewWDto request);
}
