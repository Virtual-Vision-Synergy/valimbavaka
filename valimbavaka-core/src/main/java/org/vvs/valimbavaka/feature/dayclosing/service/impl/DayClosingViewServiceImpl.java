package org.vvs.valimbavaka.feature.dayclosing.service.impl;

import java.time.LocalDate;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import org.vvs.valimbavaka.feature.day.domain.DayStatus;
import org.vvs.valimbavaka.feature.dayclosing.domain.DayClosingCount;
import org.vvs.valimbavaka.feature.dayclosing.dto.ClosingLineRDto;
import org.vvs.valimbavaka.feature.dayclosing.dto.ClosingViewLineRDto;
import org.vvs.valimbavaka.feature.dayclosing.dto.ClosingViewLocationRDto;
import org.vvs.valimbavaka.feature.dayclosing.dto.DayClosingViewRDto;
import org.vvs.valimbavaka.feature.dayclosing.repository.DayClosingCountRepository;
import org.vvs.valimbavaka.feature.dayclosing.service.DayClosingService;
import org.vvs.valimbavaka.feature.dayclosing.service.DayClosingViewService;

@Service
@Transactional(readOnly = true)
public class DayClosingViewServiceImpl implements DayClosingViewService {

    private final DayClosingService dayClosingService;
    private final DayClosingCountRepository countRepository;
    private final ClosingAuthor closingAuthor;

    DayClosingViewServiceImpl(
            DayClosingService dayClosingService,
            DayClosingCountRepository countRepository,
            ClosingAuthor closingAuthor) {
        this.dayClosingService = dayClosingService;
        this.countRepository = countRepository;
        this.closingAuthor = closingAuthor;
    }

    @Override
    public DayClosingViewRDto getView(@Nullable LocalDate date) {
        var closing = dayClosingService.getClosing(date);
        var closed = closing.status() == DayStatus.CLOSED;
        var blind = closingAuthor.current().blind() && !closed;
        var counts = countRepository.findByBusinessDayId(closing.businessDayId()).stream()
                .collect(Collectors.toMap(
                        count -> new LineKey(count.getLocationId(), count.getArticleId()), Function.identity()));
        var locations = closing.locations().stream()
                .map(location -> new ClosingViewLocationRDto(
                        location.locationId(),
                        location.code(),
                        location.label(),
                        location.lines().stream()
                                .map(line -> view(
                                        line, counts.get(new LineKey(location.locationId(), line.articleId())), closed))
                                .map(line -> blind ? line.blind() : line)
                                .toList()))
                .toList();
        return new DayClosingViewRDto(closing.businessDayId(), closing.businessDate(), closing.status(), locations);
    }

    private static ClosingViewLineRDto view(ClosingLineRDto line, @Nullable DayClosingCount count, boolean closed) {
        var view = ClosingViewLineRDto.of(line);
        if (count == null) {
            return view;
        }
        return view.counted(count, closed ? count.getTheoreticalQuantity() : line.theoretical());
    }

    private record LineKey(UUID locationId, UUID articleId) {}
}
