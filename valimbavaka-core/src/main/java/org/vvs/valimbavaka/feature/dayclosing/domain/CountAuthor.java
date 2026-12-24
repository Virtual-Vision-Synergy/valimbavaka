package org.vvs.valimbavaka.feature.dayclosing.domain;

import java.util.UUID;

import org.jspecify.annotations.Nullable;

/** Who counts: {@code reviewer} for the administrator, whose own gaps need no review and who gives any reason (JR-11). */
public record CountAuthor(@Nullable UUID userId, boolean reviewer) {}
