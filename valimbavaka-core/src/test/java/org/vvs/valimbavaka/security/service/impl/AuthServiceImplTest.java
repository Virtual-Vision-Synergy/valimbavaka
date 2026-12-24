package org.vvs.valimbavaka.security.service.impl;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.password.PasswordEncoder;

import org.vvs.valimbavaka.core.exception.UnauthorizedException;
import org.vvs.valimbavaka.security.AuthProperties;
import org.vvs.valimbavaka.security.AuthenticatedUser;
import org.vvs.valimbavaka.security.AuthenticatedUserLoader;
import org.vvs.valimbavaka.security.LockPolicy;
import org.vvs.valimbavaka.security.RefreshTokenStore;
import org.vvs.valimbavaka.security.RefreshTokenStore.StoredRefreshToken;
import org.vvs.valimbavaka.security.jwt.JwtProperties;
import org.vvs.valimbavaka.security.jwt.JwtService;
import org.vvs.valimbavaka.security.jwt.TokenIssuer;

@ExtendWith(MockitoExtension.class)
class AuthServiceImplTest {

    private static final Instant NOW = Instant.parse("2026-10-19T08:00:00Z");
    private static final String EMAIL = "vendeuse@valimbavaka.mg";
    private static final String RAW_PASSWORD = "mot-de-passe-long-et-valide";
    private static final String PASSWORD_HASH = "{bcrypt}hash";
    private static final String DUMMY_HASH = "{bcrypt}dummy";
    private static final String ACCESS_TOKEN = "access.jwt.token";
    private static final LockPolicy LOCK_POLICY = new LockPolicy(5, Duration.ofMinutes(5), Duration.ofHours(1));

    private static final Duration GRACE = Duration.ofSeconds(30);

    @Mock
    private AuthenticatedUserLoader users;

    @Mock
    private RefreshTokenStore refreshTokens;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private JwtService jwtService;

    private AuthServiceImpl sut;

    @BeforeEach
    void setUp() {
        when(passwordEncoder.encode(anyString())).thenReturn(DUMMY_HASH);
        var jwtProperties = new JwtProperties(
                "secret-de-test-de-32-caracteres-min!",
                Duration.ofMinutes(15),
                Duration.ofDays(7),
                Duration.ofSeconds(30));
        var authProperties = new AuthProperties(5, Duration.ofMinutes(5), Duration.ofHours(1), GRACE, false);
        var clock = Clock.fixed(NOW, ZoneOffset.UTC);
        var tokenIssuer = new TokenIssuer(jwtService, refreshTokens, jwtProperties, clock);
        sut = new AuthServiceImpl(users, refreshTokens, passwordEncoder, tokenIssuer, authProperties, clock);
    }

    @Test
    void login_validCredentials_returnsTokensForTheRoleStoredOnTheAccount() {
        // Arrange
        var user = user(true, null);
        when(users.findByEmail(EMAIL)).thenReturn(Optional.of(user));
        when(passwordEncoder.matches(RAW_PASSWORD, PASSWORD_HASH)).thenReturn(true);
        when(jwtService.issueAccessToken(user)).thenReturn(ACCESS_TOKEN);

        // Act
        var tokens = sut.login("  Vendeuse@Valimbavaka.mg ", RAW_PASSWORD);

        // Assert
        assertThat(tokens.accessToken()).isEqualTo(ACCESS_TOKEN);
        assertThat(tokens.user().role()).isEqualTo("SELLER");
        assertThat(tokens.refreshToken()).isNotBlank();
        verify(users).recordSuccess(user.id());
        verify(refreshTokens).save(eq(user.id()), any(UUID.class), anyString(), eq(NOW.plus(Duration.ofDays(7))));
    }

    @Test
    void login_wrongPassword_throwsBadCredentialsAndRecordsFailure() {
        // Arrange
        var user = user(true, null);
        when(users.findByEmail(EMAIL)).thenReturn(Optional.of(user));
        when(passwordEncoder.matches(RAW_PASSWORD, PASSWORD_HASH)).thenReturn(false);

        // Act + Assert
        assertThatThrownBy(() -> sut.login(EMAIL, RAW_PASSWORD)).isInstanceOf(BadCredentialsException.class);
        verify(users).recordFailure(user.id(), LOCK_POLICY);
        verify(refreshTokens, never()).save(any(), any(), anyString(), any());
    }

    @Test
    void login_unknownEmail_throwsSameBadCredentialsAndComparesAgainstDummyHash() {
        // Arrange
        when(users.findByEmail(EMAIL)).thenReturn(Optional.empty());
        when(passwordEncoder.matches(RAW_PASSWORD, DUMMY_HASH)).thenReturn(false);

        // Act + Assert
        assertThatThrownBy(() -> sut.login(EMAIL, RAW_PASSWORD))
                .isInstanceOf(BadCredentialsException.class)
                .hasMessage("Identifiants invalides");
        verify(passwordEncoder).matches(RAW_PASSWORD, DUMMY_HASH);
    }

    @Test
    void login_inactiveAccount_throwsBadCredentialsEvenWithGoodPassword() {
        // Arrange
        when(users.findByEmail(EMAIL)).thenReturn(Optional.of(user(false, null)));
        when(passwordEncoder.matches(RAW_PASSWORD, PASSWORD_HASH)).thenReturn(true);

        // Act + Assert
        assertThatThrownBy(() -> sut.login(EMAIL, RAW_PASSWORD)).isInstanceOf(BadCredentialsException.class);
        verify(jwtService, never()).issueAccessToken(any());
    }

    @Test
    void login_lockedAccount_throwsBadCredentialsEvenWithGoodPassword() {
        // Arrange
        when(users.findByEmail(EMAIL)).thenReturn(Optional.of(user(true, NOW.plusSeconds(60))));
        when(passwordEncoder.matches(RAW_PASSWORD, PASSWORD_HASH)).thenReturn(true);

        // Act + Assert
        assertThatThrownBy(() -> sut.login(EMAIL, RAW_PASSWORD))
                .isInstanceOf(BadCredentialsException.class)
                .hasMessage("Identifiants invalides");
        verify(jwtService, never()).issueAccessToken(any());
        verify(users, never()).recordFailure(any(), any());
    }

    @Test
    void login_wrongPasswordOnLockedAccount_stillCountsAsAFailure() {
        // Arrange
        var user = user(true, NOW.plusSeconds(60));
        when(users.findByEmail(EMAIL)).thenReturn(Optional.of(user));
        when(passwordEncoder.matches(RAW_PASSWORD, PASSWORD_HASH)).thenReturn(false);

        // Act + Assert
        assertThatThrownBy(() -> sut.login(EMAIL, RAW_PASSWORD)).isInstanceOf(BadCredentialsException.class);
        verify(users).recordFailure(user.id(), LOCK_POLICY);
    }

    @Test
    void refresh_validToken_revokesOldOneAndKeepsTheSameFamily() {
        // Arrange
        var user = user(true, null);
        var familyId = UUID.randomUUID();
        var stored = new StoredRefreshToken(UUID.randomUUID(), user.id(), familyId, NOW.plusSeconds(3600), false, null);
        when(refreshTokens.findByHash(anyString())).thenReturn(Optional.of(stored));
        when(users.findById(user.id())).thenReturn(Optional.of(user));
        when(jwtService.issueAccessToken(user)).thenReturn(ACCESS_TOKEN);
        when(refreshTokens.rotate(stored.id(), NOW)).thenReturn(true);

        // Act
        var tokens = sut.refresh("raw-refresh-token");

        // Assert
        assertThat(tokens.accessToken()).isEqualTo(ACCESS_TOKEN);
        verify(refreshTokens).rotate(stored.id(), NOW);
        verify(refreshTokens).save(eq(user.id()), eq(familyId), anyString(), any(Instant.class));
    }

    @Test
    void refresh_tokenRotatedAFewSecondsAgo_opensANewTokenInTheSameFamily() {
        // Arrange
        var user = user(true, null);
        var stored = rotated(user.id(), NOW.minusSeconds(29));
        when(refreshTokens.findByHash(anyString())).thenReturn(Optional.of(stored));
        when(refreshTokens.hasActiveToken(stored.familyId())).thenReturn(true);
        when(users.findById(user.id())).thenReturn(Optional.of(user));
        when(jwtService.issueAccessToken(user)).thenReturn(ACCESS_TOKEN);

        // Act
        var tokens = sut.refresh("token");

        // Assert
        assertThat(tokens.accessToken()).isEqualTo(ACCESS_TOKEN);
        verify(refreshTokens).save(eq(user.id()), eq(stored.familyId()), anyString(), any(Instant.class));
        verify(refreshTokens, never()).revokeFamily(any());
    }

    @Test
    void refresh_tokenRotatedByAnotherTabMeanwhile_opensANewTokenInsteadOfAConflict() {
        // Arrange
        var user = user(true, null);
        var after = rotated(user.id(), NOW);
        var before = new StoredRefreshToken(after.id(), user.id(), after.familyId(), after.expiresAt(), false, null);
        when(refreshTokens.findByHash(anyString()))
                .thenReturn(Optional.of(before))
                .thenReturn(Optional.of(after));
        when(refreshTokens.rotate(before.id(), NOW)).thenReturn(false);
        when(refreshTokens.hasActiveToken(after.familyId())).thenReturn(true);
        when(users.findById(user.id())).thenReturn(Optional.of(user));
        when(jwtService.issueAccessToken(user)).thenReturn(ACCESS_TOKEN);

        // Act + Assert
        assertThat(sut.refresh("token").accessToken()).isEqualTo(ACCESS_TOKEN);
        verify(refreshTokens, never()).revokeFamily(any());
    }

    @Test
    void refresh_tokenRotatedBeforeTheGraceWindow_revokesWholeFamily() {
        // Arrange
        var stored = rotated(UUID.randomUUID(), NOW.minus(GRACE));
        when(refreshTokens.findByHash(anyString())).thenReturn(Optional.of(stored));

        // Act + Assert
        assertThatThrownBy(() -> sut.refresh("reused-token")).isInstanceOf(UnauthorizedException.class);
        verify(refreshTokens).revokeFamily(stored.familyId());
    }

    @Test
    void refresh_tokenJustRotatedInAClosedSession_isRejected() {
        // Arrange
        var stored = rotated(UUID.randomUUID(), NOW.minusSeconds(5));
        when(refreshTokens.findByHash(anyString())).thenReturn(Optional.of(stored));
        when(refreshTokens.hasActiveToken(stored.familyId())).thenReturn(false);

        // Act + Assert
        assertThatThrownBy(() -> sut.refresh("token")).isInstanceOf(UnauthorizedException.class);
        verify(refreshTokens, never()).save(any(), any(), anyString(), any());
    }

    @Test
    void refresh_revokedToken_revokesWholeFamilyAndThrowsUnauthorized() {
        // Arrange
        var familyId = UUID.randomUUID();
        var stored = new StoredRefreshToken(
                UUID.randomUUID(), UUID.randomUUID(), familyId, NOW.plusSeconds(3600), true, null);
        when(refreshTokens.findByHash(anyString())).thenReturn(Optional.of(stored));

        // Act + Assert
        assertThatThrownBy(() -> sut.refresh("reused-token")).isInstanceOf(UnauthorizedException.class);
        verify(refreshTokens).revokeFamily(familyId);
    }

    @Test
    void refresh_expiredToken_throwsUnauthorized() {
        // Arrange
        var user = user(true, null);
        var stored = new StoredRefreshToken(
                UUID.randomUUID(), user.id(), UUID.randomUUID(), NOW.minusSeconds(1), false, null);
        when(refreshTokens.findByHash(anyString())).thenReturn(Optional.of(stored));
        when(users.findById(user.id())).thenReturn(Optional.of(user));

        // Act + Assert
        assertThatThrownBy(() -> sut.refresh("expired-token")).isInstanceOf(UnauthorizedException.class);
        verify(refreshTokens, never()).rotate(any(), any());
    }

    @Test
    void refresh_deactivatedAccount_revokesFamilyAndThrowsUnauthorized() {
        // Arrange
        var user = user(false, null);
        var familyId = UUID.randomUUID();
        var stored = new StoredRefreshToken(UUID.randomUUID(), user.id(), familyId, NOW.plusSeconds(3600), false, null);
        when(refreshTokens.findByHash(anyString())).thenReturn(Optional.of(stored));
        when(users.findById(user.id())).thenReturn(Optional.of(user));

        // Act + Assert
        assertThatThrownBy(() -> sut.refresh("token")).isInstanceOf(UnauthorizedException.class);
        verify(refreshTokens).revokeFamily(familyId);
    }

    @Test
    void logout_knownToken_revokesItsFamily() {
        // Arrange
        var familyId = UUID.randomUUID();
        var stored = new StoredRefreshToken(
                UUID.randomUUID(), UUID.randomUUID(), familyId, NOW.plusSeconds(60), false, null);
        when(refreshTokens.findByHash(anyString())).thenReturn(Optional.of(stored));

        // Act
        sut.logout("token");

        // Assert
        verify(refreshTokens).revokeFamily(familyId);
    }

    @Test
    void logoutOtherSessions_knownToken_keepsOnlyTheCurrentSession() {
        // Arrange
        var userId = UUID.randomUUID();
        var familyId = UUID.randomUUID();
        var stored = new StoredRefreshToken(UUID.randomUUID(), userId, familyId, NOW.plusSeconds(60), false, null);
        when(refreshTokens.findByHash(anyString())).thenReturn(Optional.of(stored));

        // Act
        sut.logoutOtherSessions(userId, "token");

        // Assert
        verify(refreshTokens).revokeOtherFamilies(userId, familyId);
    }

    @Test
    void logoutOtherSessions_tokenOfAnotherUserOrNone_closesEverySession() {
        // Arrange
        var userId = UUID.randomUUID();
        var foreign = new StoredRefreshToken(
                UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(), NOW.plusSeconds(60), false, null);
        when(refreshTokens.findByHash(anyString())).thenReturn(Optional.of(foreign));

        // Act
        sut.logoutOtherSessions(userId, "token");
        sut.logoutOtherSessions(userId, null);

        // Assert
        verify(refreshTokens, times(2)).revokeOtherFamilies(userId, null);
    }

    private static AuthenticatedUser user(boolean enabled, Instant lockedUntil) {
        return new AuthenticatedUser(
                UUID.randomUUID(),
                EMAIL,
                "Hanta",
                "Rasolofoson",
                "SELLER",
                "Vendeuse",
                PASSWORD_HASH,
                Set.of("sales.read"),
                enabled,
                false,
                lockedUntil);
    }

    /** Jeton remplacé à {@code rotatedAt}, encore loin de son expiration. */
    private static StoredRefreshToken rotated(UUID userId, Instant rotatedAt) {
        return new StoredRefreshToken(
                UUID.randomUUID(), userId, UUID.randomUUID(), NOW.plusSeconds(3600), true, rotatedAt);
    }
}
