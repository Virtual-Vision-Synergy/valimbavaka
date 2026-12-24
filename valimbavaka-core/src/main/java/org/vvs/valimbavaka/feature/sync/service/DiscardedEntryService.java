package org.vvs.valimbavaka.feature.sync.service;

import org.vvs.valimbavaka.feature.sync.dto.DiscardedEntryWDto;

/** Saisies abandonnées sur un poste avant d'avoir été enregistrées (SYS-17). */
public interface DiscardedEntryService {

    /**
     * Trace l'abandon au journal, au nom de la personne connectée. Le contenu est celui déclaré par le poste : aucune
     * opération n'est créée ni modifiée.
     */
    void trace(DiscardedEntryWDto entry);
}
