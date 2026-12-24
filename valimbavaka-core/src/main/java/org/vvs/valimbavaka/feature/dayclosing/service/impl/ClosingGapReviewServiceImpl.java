package org.vvs.valimbavaka.feature.dayclosing.service.impl;

import java.time.Clock;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import org.vvs.valimbavaka.core.exception.BusinessException;
import org.vvs.valimbavaka.core.exception.NotFoundException;
import org.vvs.valimbavaka.feature.dayclosing.domain.ClosingGap;
import org.vvs.valimbavaka.feature.dayclosing.domain.ClosingGapReview;
import org.vvs.valimbavaka.feature.dayclosing.dto.ClosingGapEntryRDto;
import org.vvs.valimbavaka.feature.dayclosing.dto.ClosingGapFilter;
import org.vvs.valimbavaka.feature.dayclosing.dto.ClosingGapReviewWDto;
import org.vvs.valimbavaka.feature.dayclosing.repository.ClosingGapRepository;
import org.vvs.valimbavaka.feature.dayclosing.service.ClosingGapReviewService;
import org.vvs.valimbavaka.feature.journal.domain.JournalAction;
import org.vvs.valimbavaka.feature.journal.service.JournalService;
import org.vvs.valimbavaka.shared.dto.PageQuery;
import org.vvs.valimbavaka.shared.dto.PageResponse;
import org.vvs.valimbavaka.shared.dto.SortDirection;

@Service
@Transactional(readOnly = true)
public class ClosingGapReviewServiceImpl implements ClosingGapReviewService {

    static final String RESOURCE_TYPE = "CLOSING_GAP";

    private static final Set<String> SORT_FIELDS = Set.of("businessDate");
    private static final Sort TIE_BREAK = Sort.by("id");
    private static final DateTimeFormatter DATE_FORMAT = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final LocalDate FIRST_DAY = LocalDate.of(2000, 1, 1);
    private static final LocalDate LAST_DAY = LocalDate.of(9999, 12, 31);

    private final ClosingGapRepository gapRepository;
    private final ClosingGapPresenter presenter;
    private final ClosingAuthor closingAuthor;
    private final JournalService journalService;
    private final Clock clock;

    ClosingGapReviewServiceImpl(
            ClosingGapRepository gapRepository,
            ClosingGapPresenter presenter,
            ClosingAuthor closingAuthor,
            JournalService journalService,
            Clock clock) {
        this.gapRepository = gapRepository;
        this.presenter = presenter;
        this.closingAuthor = closingAuthor;
        this.journalService = journalService;
        this.clock = clock;
    }

    @Override
    public PageResponse<ClosingGapEntryRDto> getGaps(PageQuery query, ClosingGapFilter filter) {
        var from = filter.from() == null ? FIRST_DAY : filter.from();
        var to = filter.to() == null ? LAST_DAY : filter.to();
        if (to.isBefore(from)) {
            throw new BusinessException("La date de fin précède la date de début.");
        }
        var requested = query.toPageable(SORT_FIELDS, "businessDate", SortDirection.DESC);
        var sort = requested.getSort().and(TIE_BREAK);
        var page = gapRepository.search(
                from, to, filter.status(), PageRequest.of(requested.getPageNumber(), requested.getPageSize(), sort));
        return new PageResponse<>(
                presenter.present(page.getContent()),
                page.getNumber() + 1,
                page.getSize(),
                page.getTotalElements(),
                page.getTotalPages());
    }

    @Override
    @Transactional
    public ClosingGapEntryRDto review(UUID gapId, ClosingGapReviewWDto request) {
        var gap =
                gapRepository.findById(gapId).orElseThrow(() -> new NotFoundException("Écart introuvable : " + gapId));
        if (gap.getArticleId() != null && request.reason() == null) {
            throw new BusinessException("Choisissez le motif retenu pour cet écart.");
        }
        var author = closingAuthor.current().userId();
        gap.review(new ClosingGapReview(request.reason(), request.cleanNote(), clock.instant(), author));
        var entry = presenter.present(List.of(gapRepository.save(gap))).getFirst();
        journalService.record(JournalAction.UPDATE, RESOURCE_TYPE, gapId, description(gap, entry));
        return entry;
    }

    /** E.g. {@code Écart du 24/12/2026 vérifié, Boutique, ART-0031 -2 : Casse, flacon tombé}. */
    private static String description(ClosingGap gap, ClosingGapEntryRDto entry) {
        var what = entry.reference() == null ? "caisse" : entry.reference();
        var units = gap.units().stripTrailingZeros().toPlainString() + (entry.reference() == null ? " Ar" : "");
        return "Écart du %s vérifié, %s, %s %s%s"
                .formatted(DATE_FORMAT.format(gap.getBusinessDate()), entry.location(), what, units, decision(gap));
    }

    /** Reason and note, empty when there is none. */
    private static String decision(ClosingGap gap) {
        var reason = gap.getFinalReason();
        var text = Stream.of(reason == null ? null : reason.label(), gap.getReviewNote())
                .filter(Objects::nonNull)
                .collect(Collectors.joining(", "));
        return text.isEmpty() ? "" : " : " + text;
    }
}
