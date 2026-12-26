package org.vvs.valimbavaka.feature.dayclosing.service.impl;

import java.time.Clock;
import java.util.Objects;

import org.springframework.stereotype.Component;

import org.vvs.valimbavaka.core.exception.NotFoundException;
import org.vvs.valimbavaka.feature.day.service.BusinessDayService;
import org.vvs.valimbavaka.feature.dayclosing.domain.ClosedDay;
import org.vvs.valimbavaka.feature.dayclosing.domain.ClosingGap;
import org.vvs.valimbavaka.feature.dayclosing.domain.ClosingGapReview;
import org.vvs.valimbavaka.feature.dayclosing.domain.HandOver;
import org.vvs.valimbavaka.feature.dayclosing.repository.ClosingGapRepository;
import org.vvs.valimbavaka.feature.withdrawal.service.HandOverGapRecorder;

/**
 * Keeps the prepared cash that was not all received among the gaps of its day (DEP-04), in the name of the person who
 * prepared it. An administrator who prepared it and confirms it has nobody else to ask, as at the lock (JR-09).
 */
@Component
class ClosingHandOverGaps implements HandOverGapRecorder {

    private final BusinessDayService businessDayService;
    private final ClosingGapRepository gapRepository;
    private final ClosingAuthor closingAuthor;
    private final Clock clock;

    ClosingHandOverGaps(
            BusinessDayService businessDayService,
            ClosingGapRepository gapRepository,
            ClosingAuthor closingAuthor,
            Clock clock) {
        this.businessDayService = businessDayService;
        this.gapRepository = gapRepository;
        this.closingAuthor = closingAuthor;
        this.clock = clock;
    }

    @Override
    public void record(HandOverGap handOver) {
        var day = businessDayService.findDay(handOver.businessDate());
        if (day == null) {
            throw new NotFoundException("Journée introuvable : " + handOver.businessDate());
        }
        var amounts = new HandOver(
                handOver.withdrawalId(),
                handOver.number(),
                handOver.stockLocationId(),
                handOver.prepared(),
                handOver.received(),
                handOver.preparedBy());
        var gap = ClosingGap.ofHandOver(new ClosedDay(day.id(), day.businessDate()), amounts);
        reviewOwn(gap);
        gapRepository.save(gap);
    }

    @Override
    public void correct(HandOverGap handOver, String motive) {
        var known = gapRepository.findByWithdrawalId(handOver.withdrawalId());
        var equal = handOver.received().compareTo(handOver.prepared()) == 0;
        if (known.isEmpty()) {
            if (!equal) {
                record(handOver);
            }
            return;
        }
        var gap = known.get();
        gap.correctReceived(handOver.received());
        if (equal) {
            gap.review(new ClosingGapReview(
                    null, motive, clock.instant(), closingAuthor.current().userId()));
        } else {
            reviewOwn(gap);
        }
        gapRepository.save(gap);
    }

    private void reviewOwn(ClosingGap gap) {
        var author = closingAuthor.current();
        if (author.reviewer() && Objects.equals(gap.getCountedBy(), author.userId())) {
            gap.review(new ClosingGapReview(null, gap.getNote(), clock.instant(), author.userId()));
        }
    }
}
