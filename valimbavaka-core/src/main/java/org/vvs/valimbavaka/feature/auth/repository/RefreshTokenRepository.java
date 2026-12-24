package org.vvs.valimbavaka.feature.auth.repository;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import org.vvs.valimbavaka.feature.auth.domain.RefreshToken;

public interface RefreshTokenRepository extends JpaRepository<RefreshToken, UUID> {

    Optional<RefreshToken> findByTokenHash(String tokenHash);

    boolean existsByFamilyIdAndRevokedFalse(UUID familyId);

    /** Une seule de deux requêtes simultanées remplace le jeton ; l'autre obtient 0 au lieu d'un conflit de version. */
    @Modifying(clearAutomatically = true)
    @Query(
            "update RefreshToken t set t.revoked = true, t.rotatedAt = :rotatedAt where t.id = :id and t.revoked = false")
    int rotate(UUID id, Instant rotatedAt);

    @Modifying
    @Query("update RefreshToken t set t.revoked = true where t.familyId = :familyId")
    void revokeFamily(UUID familyId);

    @Modifying
    @Query("update RefreshToken t set t.revoked = true where t.userId = :userId")
    void revokeAllOfUser(UUID userId);

    @Modifying
    @Query("update RefreshToken t set t.revoked = true where t.userId = :userId and t.familyId <> :keptFamilyId")
    void revokeOtherFamilies(UUID userId, UUID keptFamilyId);
}
