package org.vvs.valimbavaka.security.jwt;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import java.util.Set;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;

import org.vvs.valimbavaka.security.AuthenticatedUser;
import org.vvs.valimbavaka.security.RefreshTokenStore;
import org.vvs.valimbavaka.support.IntegrationTest;

/** Remplacement d'un refresh token (SYS-17) : l'ancien et le nouveau changent ensemble, ou pas du tout. */
@IntegrationTest
class TokenIssuerIT {

    @Autowired
    private TokenIssuer sut;

    @Autowired
    private RefreshTokenStore refreshTokens;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    void replace_nextTokenNotSaved_leavesTheOldOneUsable() {
        // Arrange : le compte inconnu fait échouer l'enregistrement du nouveau jeton
        var hash = givenToken();
        var stored = refreshTokens.findByHash(hash).orElseThrow();
        var unknown = account(UUID.randomUUID());

        // Act + Assert
        assertThatThrownBy(() -> sut.replace(unknown, stored)).isInstanceOf(DataIntegrityViolationException.class);
        assertThat(refreshTokens.findByHash(hash).orElseThrow().revoked()).isFalse();
        assertThat(refreshTokens.hasActiveToken(stored.familyId())).isTrue();
    }

    @Test
    void replace_twiceTheSameToken_replacesItOnlyOnce() {
        // Arrange
        var stored = refreshTokens.findByHash(givenToken()).orElseThrow();
        var user = account(stored.userId());

        // Act + Assert
        assertThat(sut.replace(user, stored)).isPresent();
        assertThat(sut.replace(user, stored)).isEmpty();
        assertThat(refreshTokens.hasActiveToken(stored.familyId())).isTrue();
    }

    private String givenToken() {
        var userId = jdbcTemplate.queryForObject("select id from users limit 1", UUID.class);
        var hash = sut.hashOf(UUID.randomUUID().toString());
        refreshTokens.save(userId, UUID.randomUUID(), hash, Instant.now().plusSeconds(3600));
        return hash;
    }

    private static AuthenticatedUser account(UUID id) {
        return new AuthenticatedUser(
                id, "a@valimbavaka.mg", "Hanta", "R.", "SELLER", "Vendeuse", "", Set.of(), true, false, null);
    }
}
