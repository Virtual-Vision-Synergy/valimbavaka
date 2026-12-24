package org.vvs.valimbavaka.feature.day.service;

import java.time.Instant;
import java.util.UUID;

/**
 * Saisies gardées sur un poste pendant une coupure et envoyées après coup (SYS-17). Une opération compte toujours
 * pour la journée où le serveur la reçoit : si elle a été saisie un autre jour, la personne doit le savoir et
 * l'accepter avant.
 */
public interface LateEntryService {

    /**
     * 409 (LATE_ENTRY) si la saisie date d'un autre jour et n'a pas été acceptée ; 409 (CONFLICT) si elle date
     * d'aujourd'hui mais que la journée est déjà clôturée.
     */
    void checkOperation(Instant enteredAt, boolean accepted);

    /** 409 (LATE_ENTRY) si l'ouverture, le comptage ou la clôture vient d'un autre jour : à refaire, jamais à rejouer. */
    void checkDayStep(Instant enteredAt);

    /** Trace au journal d'une saisie d'un autre jour acceptée sur la journée d'aujourd'hui. */
    void traceAccepted(UUID entryKey, Instant enteredAt);
}
