package org.vvs.valimbavaka.feature.invoice.domain;

import java.time.Instant;
import java.time.LocalDate;

/**
 * What a credit note does not take from its invoice (FAC-04): its number, its reason, the time it was issued and the
 * {@code businessDate} it counts on, the opened day and not the day of the invoice.
 */
public record CreditNoteHeader(String number, String reason, Instant issuedAt, LocalDate businessDate) {}
