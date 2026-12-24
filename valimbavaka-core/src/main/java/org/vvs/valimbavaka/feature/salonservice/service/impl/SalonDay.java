package org.vvs.valimbavaka.feature.salonservice.service.impl;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;

/** Business day of the salon (SRV-03): from midnight to midnight in Madagascar, {@code [from, to[}. */
record SalonDay(Instant from, Instant to) {

    static final ZoneId BUSINESS_ZONE = ZoneId.of("Indian/Antananarivo");

    static SalonDay of(LocalDate day) {
        return new SalonDay(
                day.atStartOfDay(BUSINESS_ZONE).toInstant(),
                day.plusDays(1).atStartOfDay(BUSINESS_ZONE).toInstant());
    }

    static LocalDate dateOf(Instant instant) {
        return LocalDate.ofInstant(instant, BUSINESS_ZONE);
    }
}
