package org.vvs.valimbavaka.feature.user.service;

import java.util.UUID;

/** Mot de passe oublié : l'administrateur en donne un provisoire (AUTH-02). */
public interface UserPasswordService {

    /**
     * Remplace le mot de passe d'un autre compte, lève son verrouillage, impose le changement à la connexion et ferme
     * ses sessions ; tracé au journal, sans le mot de passe. 404 si le compte est inconnu, 422 pour son propre compte.
     */
    void resetPassword(UUID userId, String temporaryPassword);
}
