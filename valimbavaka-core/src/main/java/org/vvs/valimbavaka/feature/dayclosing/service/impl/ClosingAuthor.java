package org.vvs.valimbavaka.feature.dayclosing.service.impl;

import java.util.UUID;

import org.springframework.data.domain.AuditorAware;
import org.springframework.stereotype.Component;

import org.vvs.valimbavaka.feature.dayclosing.domain.CountAuthor;
import org.vvs.valimbavaka.security.CurrentPermissions;

/** The signed-in user as an author of counts: without {@value #REVIEW_GAPS}, the count is blind (JR-09). */
@Component
class ClosingAuthor {

    static final String REVIEW_GAPS = "days.review-gaps";

    private final AuditorAware<UUID> auditorAware;

    ClosingAuthor(AuditorAware<UUID> auditorAware) {
        this.auditorAware = auditorAware;
    }

    CountAuthor current() {
        return new CountAuthor(auditorAware.getCurrentAuditor().orElse(null), !CurrentPermissions.has(REVIEW_GAPS));
    }
}
