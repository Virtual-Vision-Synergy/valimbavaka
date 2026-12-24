package org.vvs.valimbavaka.feature.dayclosing.domain;

import java.util.UUID;

import org.jspecify.annotations.Nullable;

/** Who counts (JR-09): {@code blind} when the expected amount is hidden from this user until a second count. */
public record CountAuthor(@Nullable UUID userId, boolean blind) {

    static final CountAuthor SIGHTED = new CountAuthor(null, false);
}
