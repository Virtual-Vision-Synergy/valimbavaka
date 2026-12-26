package org.vvs.valimbavaka.feature.day.service;

import java.time.Instant;
import java.time.LocalDate;

import org.jspecify.annotations.Nullable;

import org.vvs.valimbavaka.feature.day.dto.BusinessDayRDto;
import org.vvs.valimbavaka.feature.day.dto.DayClosureRDto;
import org.vvs.valimbavaka.feature.day.dto.DayOpeningRDto;
import org.vvs.valimbavaka.feature.day.dto.DayOpeningWDto;
import org.vvs.valimbavaka.feature.day.dto.DayStatusRDto;

/**
 * Business day (JR-01): opened once a day by the morning dispatch, it is the frame of the day's operations. The
 * date is always today's in the business time zone (Indian/Antananarivo); {@link #requireOpenDay} is the port of
 * the features that need an opened day (sales VTE-01, deliveries, salon services).
 */
public interface BusinessDayService {

    /**
     * Dispatch grid of today: articles available at the warehouse, destinations the signed-in user may send stock to
     * (all of them once today is opened), and today's day if opened.
     */
    DayOpeningRDto getOpening();

    /** Status of today and of the last day opened before it (SRV-06), without the stock of the grid. */
    DayStatusRDto getStatus();

    /**
     * Opens today: records one morning transfer (origin {@code MORNING}, status {@code VALIDATED}) per destination
     * from the warehouse, noted {@code Ouverture de la journée du 08/11/2026} (TRF-02), moves the stock and traces
     * the opening in the journal, all or nothing. 409 if today is already opened or the warehouse does not hold
     * enough stock; 422 if a destination is the warehouse, unknown or inactive, or holds more than 100 articles; 403
     * if it is not the store and the user lacks {@code days.dispatch-all}; 404 if an article is unknown.
     */
    BusinessDayRDto openDay(DayOpeningWDto request);

    /** Today's business day whatever its status (JR-03), {@code null} when today is not opened yet. */
    @Nullable
    BusinessDayRDto findToday();

    /** Business day of the date, today when {@code null}, whatever its status; {@code null} when it was not opened. */
    @Nullable
    BusinessDayRDto findDay(@Nullable LocalDate date);

    /** Date of the oldest day before today that nobody closed (JR-06), {@code null} when there is none. */
    @Nullable
    LocalDate findForgottenDate();

    /**
     * Oldest open day that must be closed before the day of the date (JR-15), {@code null} without any. A day left open
     * before the last closing blocks nothing: that closing already counted its cash.
     */
    @Nullable
    LocalDate findBlockingDate(LocalDate date);

    /** Last closed day before the date (JR-06), the days nobody closed being skipped; {@code null} without any. */
    @Nullable
    BusinessDayRDto findLastClosedDayBefore(LocalDate date);

    /** Time today was closed (DSH-01), {@code null} while it is open or not opened yet. */
    @Nullable
    Instant findTodayClosingTime();

    /** Lock of the day of the date; {@code null} while that day is open or was never opened. */
    @Nullable
    DayClosureRDto findClosure(LocalDate date);

    /**
     * Today's business day, locked in reading until the end of the transaction: a closing running at the same time
     * (JR-06) waits for the operation, or the operation waits for it and is refused. 409 (CONFLICT) if today is not
     * opened yet or already closed.
     */
    BusinessDayRDto requireOpenDay();

    /**
     * Open day of the date (today when {@code null}), locked in writing until the end of the transaction (JR-06): the
     * closing and the saving of the evening counts of the day run one after the other. 409 (CONFLICT) if that day is
     * not opened or already closed.
     */
    BusinessDayRDto lockOpenDay(@Nullable LocalDate date);

    /**
     * Same lock as {@link #lockOpenDay}, for what ends the day: its closing and the cash put aside for the owner
     * (JR-15). 409 (CONFLICT) as well while {@link #findBlockingDate} names an older day, whose cash would be missing.
     */
    BusinessDayRDto lockDayToClose(@Nullable LocalDate date);

    /**
     * Closes the day of the date, today when {@code null} (JR-06): from then on {@link #requireOpenDay} refuses, so no sale, cancellation, credit
     * note or count is recorded for that date. The checks of the evening and the journal line belong to the caller.
     * 409 (CONFLICT) if it is not opened or already closed (two simultaneous closings: the second one fails).
     */
    BusinessDayRDto closeDay(@Nullable LocalDate date);
}
