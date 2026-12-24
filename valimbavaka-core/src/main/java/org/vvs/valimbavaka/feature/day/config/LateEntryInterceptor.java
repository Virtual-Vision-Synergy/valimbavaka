package org.vvs.valimbavaka.feature.day.config;

import java.time.Instant;
import java.time.format.DateTimeParseException;
import java.util.Optional;
import java.util.UUID;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

import org.vvs.valimbavaka.feature.day.service.LateEntryService;

/**
 * Contrôle, avant le controller, l'heure de saisie des écritures rejouées par la file du poste (SYS-17). Le poste
 * envoie {@code X-Entered-At} au rejeu seulement ; sans cet en-tête, la requête est une saisie directe.
 */
@Component
class LateEntryInterceptor implements HandlerInterceptor {

    static final String ENTERED_AT_HEADER = "X-Entered-At";
    static final String LATE_ENTRY_HEADER = "X-Late-Entry";
    static final String ACCEPTED = "accepted";

    private static final Logger log = LoggerFactory.getLogger(LateEntryInterceptor.class);
    private static final String KEY_HEADER = "Idempotency-Key";
    private static final String DAYS_PATH = "/api/v1/days";

    private final LateEntryService lateEntryService;

    LateEntryInterceptor(LateEntryService lateEntryService) {
        this.lateEntryService = lateEntryService;
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        var enteredAt = enteredAt(request);
        if (enteredAt.isEmpty() || "GET".equals(request.getMethod())) {
            return true;
        }
        if (!request.getRequestURI().startsWith(DAYS_PATH)) {
            lateEntryService.checkOperation(enteredAt.get(), isAccepted(request));
        } else if (request.getParameter("date") == null) { // une date explicite vise toujours la bonne journée
            lateEntryService.checkDayStep(enteredAt.get());
        }
        return true;
    }

    /** L'opération est déjà enregistrée : une trace impossible à écrire se signale dans les logs, sans l'annuler. */
    @Override
    public void afterCompletion(
            HttpServletRequest request, HttpServletResponse response, Object handler, @Nullable Exception failure) {
        var enteredAt = enteredAt(request);
        if (enteredAt.isEmpty() || !isAccepted(request) || response.getStatus() >= 400) {
            return;
        }
        try {
            lateEntryService.traceAccepted(UUID.fromString(request.getHeader(KEY_HEADER)), enteredAt.get());
        } catch (RuntimeException ex) {
            log.error("Saisie tardive acceptée mais non tracée au journal", ex);
        }
    }

    private static boolean isAccepted(HttpServletRequest request) {
        return ACCEPTED.equals(request.getHeader(LATE_ENTRY_HEADER));
    }

    private static Optional<Instant> enteredAt(HttpServletRequest request) {
        var header = request.getHeader(ENTERED_AT_HEADER);
        try {
            return header == null ? Optional.empty() : Optional.of(Instant.parse(header));
        } catch (DateTimeParseException ex) {
            log.warn("En-tête {} illisible, saisie traitée comme une saisie directe", ENTERED_AT_HEADER);
            return Optional.empty();
        }
    }
}
