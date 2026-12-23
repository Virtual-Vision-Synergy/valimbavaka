package org.vvs.valimbavaka.feature.user.service.impl;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.AuditorAware;
import org.springframework.security.crypto.password.PasswordEncoder;

import org.vvs.valimbavaka.core.exception.BusinessException;
import org.vvs.valimbavaka.core.exception.NotFoundException;
import org.vvs.valimbavaka.feature.journal.domain.JournalAction;
import org.vvs.valimbavaka.feature.journal.service.JournalService;
import org.vvs.valimbavaka.feature.user.domain.Role;
import org.vvs.valimbavaka.feature.user.domain.User;
import org.vvs.valimbavaka.feature.user.domain.UserProfile;
import org.vvs.valimbavaka.feature.user.repository.UserRepository;
import org.vvs.valimbavaka.security.LockPolicy;
import org.vvs.valimbavaka.security.RefreshTokenStore;

/** Mot de passe oublié : provisoire, à changer à la connexion ; sessions fermées et verrouillage levé. */
@ExtendWith(MockitoExtension.class)
class UserPasswordServiceImplTest {

    private static final UUID USER_ID = UUID.randomUUID();
    private static final String TEMPORARY = "provisoire-tres-long";
    private static final LockPolicy LOCK_AT_ONCE = new LockPolicy(1, Duration.ofMinutes(15), Duration.ofHours(1));

    @Mock
    private UserRepository userRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private RefreshTokenStore refreshTokenStore;

    @Mock
    private JournalService journalService;

    @Mock
    private AuditorAware<UUID> auditorAware;

    @Mock
    private Role role;

    @InjectMocks
    private UserPasswordServiceImpl sut;

    @Test
    void resetPassword_lockedAccount_unlocksForcesChangeAndClosesSessions() {
        // Arrange
        var user = User.create(new UserProfile("hanta@valimbavaka.mg", "Hanta", "Rakoto"), "ancien", role);
        user.registerFailedLogin(Instant.EPOCH, LOCK_AT_ONCE);
        when(auditorAware.getCurrentAuditor()).thenReturn(Optional.of(UUID.randomUUID()));
        when(userRepository.findById(USER_ID)).thenReturn(Optional.of(user));
        when(passwordEncoder.encode(TEMPORARY)).thenReturn("nouveau");

        // Act
        sut.resetPassword(USER_ID, TEMPORARY);

        // Assert
        assertThat(user.getPasswordHash()).isEqualTo("nouveau");
        assertThat(user.isPasswordChangeRequired()).isTrue();
        assertThat(user.getFailedAttempts()).isZero();
        assertThat(user.getLockedUntil()).isNull();
        verify(refreshTokenStore).revokeOtherFamilies(USER_ID, null);
        verify(journalService)
                .record(
                        JournalAction.UPDATE,
                        "USER",
                        USER_ID,
                        "Réinitialisation du mot de passe de l'utilisateur hanta@valimbavaka.mg");
    }

    @Test
    void resetPassword_ownAccount_throwsBusinessException() {
        // Arrange
        when(auditorAware.getCurrentAuditor()).thenReturn(Optional.of(USER_ID));

        // Act + Assert
        assertThatThrownBy(() -> sut.resetPassword(USER_ID, TEMPORARY)).isInstanceOf(BusinessException.class);
        verifyNoInteractions(userRepository, refreshTokenStore, journalService);
    }

    @Test
    void resetPassword_unknownUser_throwsNotFound() {
        // Arrange
        when(auditorAware.getCurrentAuditor()).thenReturn(Optional.empty());
        when(userRepository.findById(USER_ID)).thenReturn(Optional.empty());

        // Act + Assert
        assertThatThrownBy(() -> sut.resetPassword(USER_ID, TEMPORARY)).isInstanceOf(NotFoundException.class);
        verifyNoInteractions(refreshTokenStore, journalService);
    }
}
