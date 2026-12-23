package org.vvs.valimbavaka.feature.user.service.impl;

import java.util.Objects;
import java.util.UUID;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.AuditorAware;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import org.vvs.valimbavaka.core.exception.BusinessException;
import org.vvs.valimbavaka.core.exception.NotFoundException;
import org.vvs.valimbavaka.feature.journal.domain.JournalAction;
import org.vvs.valimbavaka.feature.journal.service.JournalService;
import org.vvs.valimbavaka.feature.user.repository.UserRepository;
import org.vvs.valimbavaka.feature.user.service.UserPasswordService;
import org.vvs.valimbavaka.security.RefreshTokenStore;

@Service
@Transactional(readOnly = true)
public class UserPasswordServiceImpl implements UserPasswordService {

    private static final Logger log = LoggerFactory.getLogger(UserPasswordServiceImpl.class);

    private static final String RESOURCE_TYPE = "USER";
    private static final String OWN_ACCOUNT =
            "Un administrateur ne réinitialise pas son propre mot de passe : un autre administrateur doit le faire.";

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final RefreshTokenStore refreshTokenStore;
    private final JournalService journalService;
    private final AuditorAware<UUID> auditorAware;

    public UserPasswordServiceImpl(
            UserRepository userRepository,
            PasswordEncoder passwordEncoder,
            RefreshTokenStore refreshTokenStore,
            JournalService journalService,
            AuditorAware<UUID> auditorAware) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.refreshTokenStore = refreshTokenStore;
        this.journalService = journalService;
        this.auditorAware = auditorAware;
    }

    @Override
    @Transactional
    public void resetPassword(UUID userId, String temporaryPassword) {
        if (auditorAware.getCurrentAuditor().filter(userId::equals).isPresent()) {
            throw new BusinessException(OWN_ACCOUNT);
        }
        var user = userRepository
                .findById(userId)
                .orElseThrow(() -> new NotFoundException("Utilisateur introuvable : " + userId));
        user.resetPassword(Objects.requireNonNull(passwordEncoder.encode(temporaryPassword)));
        refreshTokenStore.revokeOtherFamilies(userId, null);
        journalService.record(
                JournalAction.UPDATE,
                RESOURCE_TYPE,
                userId,
                "Réinitialisation du mot de passe de l'utilisateur " + user.getEmail());
        log.info("Mot de passe de l'utilisateur {} réinitialisé", userId);
    }
}
