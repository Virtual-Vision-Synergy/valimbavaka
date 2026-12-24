package org.vvs.valimbavaka.feature.dayclosing.domain;

import java.time.LocalDate;
import java.util.UUID;

/** Day being locked. */
public record ClosedDay(UUID id, LocalDate date) {}
