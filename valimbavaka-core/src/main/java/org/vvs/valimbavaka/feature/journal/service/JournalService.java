package org.vvs.valimbavaka.feature.journal.service;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import org.jspecify.annotations.Nullable;

import org.vvs.valimbavaka.feature.journal.domain.JournalAction;
import org.vvs.valimbavaka.feature.journal.domain.JournalEntry.Subject;
import org.vvs.valimbavaka.feature.journal.dto.JournalEntryRDto;
import org.vvs.valimbavaka.shared.dto.PageQuery;
import org.vvs.valimbavaka.shared.dto.PageResponse;

/** Brique commune de traçabilité : chaque module appelle {@link #record} pour toute opération métier. */
public interface JournalService {

    /**
     * Ajoute une ligne horodatée au nom de l'utilisateur authentifié (« Système » hors requête
     * authentifiée). S'exécute dans la transaction de l'appelant : si la trace ne peut pas être écrite,
     * l'opération métier est annulée plutôt que de rester sans trace.
     *
     * @param resourceType type de la ressource en majuscules (ex. {@code USER})
     * @param description libellé lisible par l'administrateur, sans donnée sensible (mot de passe, jeton)
     */
    void record(JournalAction action, String resourceType, UUID resourceId, String description);

    /**
     * Comme {@link #record}, pour les lignes d'une même opération (les mouvements d'une ouverture) : l'auteur n'est
     * cherché qu'une fois. Une ligne par sujet, dans l'ordre donné.
     */
    void recordAll(JournalAction action, List<Subject> subjects);

    /**
     * @param date jour de Madagascar à lister ; null = tout le journal. Avec un jour, l'ordre par défaut est chronologique.
     */
    PageResponse<JournalEntryRDto> getEntries(PageQuery query, @Nullable LocalDate date);

    /**
     * Historique d'une ressource (LIV-06) : ses seules lignes, de la plus ancienne à la plus récente par défaut. Le
     * droit de lire la ressource est vérifié par la feature appelante, pas ici.
     */
    PageResponse<JournalEntryRDto> getResourceEntries(String resourceType, UUID resourceId, PageQuery query);
}
