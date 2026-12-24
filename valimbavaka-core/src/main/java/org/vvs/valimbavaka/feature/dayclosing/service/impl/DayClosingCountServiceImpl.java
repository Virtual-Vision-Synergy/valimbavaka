package org.vvs.valimbavaka.feature.dayclosing.service.impl;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import org.vvs.valimbavaka.core.exception.BusinessException;
import org.vvs.valimbavaka.core.exception.ConflictException;
import org.vvs.valimbavaka.core.exception.NotFoundException;
import org.vvs.valimbavaka.feature.article.dto.ArticleRDto;
import org.vvs.valimbavaka.feature.article.service.ArticleService;
import org.vvs.valimbavaka.feature.day.domain.DayStatus;
import org.vvs.valimbavaka.feature.day.service.BusinessDayService;
import org.vvs.valimbavaka.feature.dayclosing.domain.ClosingGapReason;
import org.vvs.valimbavaka.feature.dayclosing.domain.CountAuthor;
import org.vvs.valimbavaka.feature.dayclosing.domain.CountResult;
import org.vvs.valimbavaka.feature.dayclosing.domain.DayClosingCount;
import org.vvs.valimbavaka.feature.dayclosing.dto.ClosingCountWDto;
import org.vvs.valimbavaka.feature.dayclosing.dto.ClosingLineRDto;
import org.vvs.valimbavaka.feature.dayclosing.dto.DayClosingCountsWDto;
import org.vvs.valimbavaka.feature.dayclosing.dto.DayClosingRDto;
import org.vvs.valimbavaka.feature.dayclosing.dto.DayClosingViewRDto;
import org.vvs.valimbavaka.feature.dayclosing.repository.DayClosingCountRepository;
import org.vvs.valimbavaka.feature.dayclosing.service.DayClosingCountService;
import org.vvs.valimbavaka.feature.dayclosing.service.DayClosingService;
import org.vvs.valimbavaka.feature.dayclosing.service.DayClosingViewService;
import org.vvs.valimbavaka.feature.journal.domain.JournalAction;
import org.vvs.valimbavaka.feature.journal.service.JournalService;

/** Saves the evening counts of a closing (JR-05), blind for a user who may not review the gaps (JR-09). */
@Service
@Transactional(readOnly = true)
public class DayClosingCountServiceImpl implements DayClosingCountService {

    /** Same resource type as the day itself (JR-01): the journal of the day shows its counts. */
    static final String RESOURCE_TYPE = "BUSINESS_DAY";

    private static final DateTimeFormatter DATE_FORMAT = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private final BusinessDayService businessDayService;
    private final DayClosingService dayClosingService;
    private final DayClosingViewService viewService;
    private final DayClosingCountRepository countRepository;
    private final ArticleService articleService;
    private final ClosingAuthor closingAuthor;
    private final JournalService journalService;
    private final Clock clock;

    DayClosingCountServiceImpl(
            BusinessDayService businessDayService,
            DayClosingService dayClosingService,
            DayClosingViewService viewService,
            DayClosingCountRepository countRepository,
            ArticleService articleService,
            ClosingAuthor closingAuthor,
            JournalService journalService,
            Clock clock) {
        this.businessDayService = businessDayService;
        this.dayClosingService = dayClosingService;
        this.viewService = viewService;
        this.countRepository = countRepository;
        this.articleService = articleService;
        this.closingAuthor = closingAuthor;
        this.journalService = journalService;
        this.clock = clock;
    }

    @Override
    @Transactional
    public DayClosingViewRDto saveCounts(@Nullable LocalDate date, DayClosingCountsWDto request) {
        // The day is locked first: a closing running at the same time (JR-06) finishes before this count is read.
        businessDayService.lockOpenDay(date);
        var closing = dayClosingService.getClosing(date);
        if (closing.status() != DayStatus.OPEN) {
            throw new ConflictException(
                    "La journée du %s est déjà clôturée.".formatted(DATE_FORMAT.format(closing.businessDate())));
        }
        var entries = resolve(closing, request.counts());
        var author = closingAuthor.current();
        check(entries, author);
        var saved = persist(closing.businessDayId(), entries, author);
        if (!saved.isEmpty()) {
            journalService.record(
                    JournalAction.UPDATE, RESOURCE_TYPE, closing.businessDayId(), description(closing, saved));
        }
        return viewService.getView(date);
    }

    /** Matches each count with its line of the closing (404 if none) and refuses a line sent twice (422). */
    private static Map<LineKey, Entry> resolve(DayClosingRDto closing, List<ClosingCountWDto> counts) {
        var lines = linesByKey(closing);
        var entries = new LinkedHashMap<LineKey, Entry>();
        for (var count : counts) {
            var key = new LineKey(count.locationId(), count.articleId());
            var line = lines.get(key);
            if (line == null) {
                var message = "L'article %s n'a pas de ligne dans la clôture de l'emplacement %s.";
                throw new NotFoundException(message.formatted(count.articleId(), count.locationId()));
            }
            if (entries.put(key, new Entry(count, line)) != null) {
                var message = "Un article ne peut être compté qu'une fois par emplacement : %s.";
                throw new BusinessException(message.formatted(line.reference()));
            }
        }
        return entries;
    }

    private static Map<LineKey, ClosingLineRDto> linesByKey(DayClosingRDto closing) {
        var lines = new HashMap<LineKey, ClosingLineRDto>();
        for (var location : closing.locations()) {
            for (var line : location.lines()) {
                lines.put(new LineKey(location.locationId(), line.articleId()), line);
            }
        }
        return lines;
    }

    /** A piece is counted whole; a user who counts blind explains a reason in words and cannot blame the entry. */
    private void check(Map<LineKey, Entry> entries, CountAuthor author) {
        var ids = entries.keySet().stream().map(LineKey::articleId).collect(Collectors.toSet());
        var units = articleService.getArticlesByIds(ids).stream()
                .collect(Collectors.toMap(ArticleRDto::id, ArticleRDto::unit));
        for (var entry : entries.values()) {
            var line = entry.line();
            var unit = units.get(line.articleId());
            if (unit != null) {
                unit.requireValid(entry.count().counted(), line.reference() + " · " + line.name());
            }
            if (author.blind()) {
                requireExplained(entry);
            }
        }
    }

    private static void requireExplained(Entry entry) {
        var reason = entry.count().reason();
        if (reason == ClosingGapReason.ENTRY_ERROR) {
            throw new BusinessException("Seul l'administrateur peut retenir une erreur de saisie : %s."
                    .formatted(entry.line().reference()));
        }
        if (reason != null && entry.count().cleanNote() == null) {
            throw new BusinessException("Écrivez ce qui s'est passé pour expliquer l'écart : %s."
                    .formatted(entry.line().reference()));
        }
    }

    /** Creates or replaces the count of each line; returns the lines that changed. */
    private List<DayClosingCount> persist(UUID dayId, Map<LineKey, Entry> entries, CountAuthor author) {
        var existing = new HashMap<LineKey, DayClosingCount>();
        for (var count : countRepository.findByBusinessDayId(dayId)) {
            existing.put(new LineKey(count.getLocationId(), count.getArticleId()), count);
        }
        var now = clock.instant();
        var changed = new ArrayList<DayClosingCount>();
        for (var mapEntry : entries.entrySet()) {
            var key = mapEntry.getKey();
            var result = mapEntry.getValue().result(now, author);
            var current = existing.get(key);
            if (current == null) {
                changed.add(DayClosingCount.create(dayId, key.locationId(), key.articleId(), result));
            } else if (current.recount(result)) {
                changed.add(current);
            }
        }
        return countRepository.saveAll(changed);
    }

    /** E.g. {@code Comptage de clôture du 11/11/2026 : 12 ligne(s) enregistrée(s), dont 3 écart(s)}. */
    private static String description(DayClosingRDto closing, List<DayClosingCount> saved) {
        var gaps = saved.stream().filter(DayClosingCount::hasGap).count();
        return "Comptage de clôture du %s : %d ligne(s) enregistrée(s), dont %d écart(s)"
                .formatted(DATE_FORMAT.format(closing.businessDate()), saved.size(), gaps);
    }

    private record LineKey(UUID locationId, UUID articleId) {}

    private record Entry(ClosingCountWDto count, ClosingLineRDto line) {

        CountResult result(Instant at, CountAuthor author) {
            return new CountResult(count.counted(), line.theoretical(), count.reason(), count.cleanNote(), at, author);
        }
    }
}
