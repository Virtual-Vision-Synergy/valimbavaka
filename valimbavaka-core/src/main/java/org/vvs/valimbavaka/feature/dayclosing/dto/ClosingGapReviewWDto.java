package org.vvs.valimbavaka.feature.dayclosing.dto;

import jakarta.validation.constraints.Size;

import org.jspecify.annotations.Nullable;

import org.vvs.valimbavaka.feature.dayclosing.domain.ClosingGapReason;

/** Decision of the administrator on a gap (JR-09): the reason kept, required for an article, and a note. */
public record ClosingGapReviewWDto(
        @Nullable ClosingGapReason reason,

        @Size(max = 300, message = "La note accepte {max} caractères au maximum") @Nullable
        String note) {

    /** Note without spaces around, {@code null} when it says nothing. */
    public @Nullable String cleanNote() {
        return note == null || note.isBlank() ? null : note.strip();
    }
}
