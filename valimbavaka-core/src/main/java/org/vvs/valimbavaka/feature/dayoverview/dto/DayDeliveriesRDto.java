package org.vvs.valimbavaka.feature.dayoverview.dto;

/** Orders of today, late ones included (LIV-10), in total and per status; {@code onRound} is the part of the round still to do. */
public record DayDeliveriesRDto(
        long total, long toPrepare, long onRound, long delivered, long failed, long cancelled) {}
