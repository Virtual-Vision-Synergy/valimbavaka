package org.vvs.valimbavaka.security;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import org.jspecify.annotations.Nullable;

/** Port de persistance des refresh tokens (stockés hachés, jamais en clair). */
public interface RefreshTokenStore {

    void save(UUID userId, UUID familyId, String tokenHash, Instant expiresAt);

    Optional<StoredRefreshToken> findByHash(String tokenHash);

    /**
     * Remplace le jeton lors d'un renouvellement, en une seule écriture : {@code false} s'il l'était déjà ou si sa
     * session est fermée, sans jamais lever de conflit entre deux onglets (SYS-17).
     */
    boolean rotate(UUID tokenId, Instant rotatedAt);

    /** La session a encore un jeton utilisable ; faux après une déconnexion ou une révocation. */
    boolean hasActiveToken(UUID familyId);

    /** Réutilisation d'un ancien jeton : toute la famille est révoquée (convention §9.2). */
    void revokeFamily(UUID familyId);

    /** Ferme toutes les sessions du compte, sauf {@code keptFamilyId} si elle est donnée. */
    void revokeOtherFamilies(UUID userId, @Nullable UUID keptFamilyId);

    /** {@code rotatedAt} : heure du renouvellement qui a remplacé le jeton, nulle si la session a été fermée avant. */
    record StoredRefreshToken(
            UUID id,
            UUID userId,
            UUID familyId,
            Instant expiresAt,
            boolean revoked,
            @Nullable Instant rotatedAt) {}
}
