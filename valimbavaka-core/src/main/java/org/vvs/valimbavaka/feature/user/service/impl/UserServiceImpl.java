package org.vvs.valimbavaka.feature.user.service.impl;

import java.math.BigDecimal;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.AuditorAware;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import org.vvs.valimbavaka.core.exception.BusinessException;
import org.vvs.valimbavaka.core.exception.ConflictException;
import org.vvs.valimbavaka.core.exception.NotFoundException;
import org.vvs.valimbavaka.feature.journal.domain.JournalAction;
import org.vvs.valimbavaka.feature.journal.service.JournalService;
import org.vvs.valimbavaka.feature.referential.service.ReferentialService;
import org.vvs.valimbavaka.feature.user.config.AdminAccountProperties;
import org.vvs.valimbavaka.feature.user.domain.Role;
import org.vvs.valimbavaka.feature.user.domain.RoleName;
import org.vvs.valimbavaka.feature.user.domain.SellerTerms;
import org.vvs.valimbavaka.feature.user.domain.User;
import org.vvs.valimbavaka.feature.user.domain.UserProfile;
import org.vvs.valimbavaka.feature.user.dto.CreateUserWDto;
import org.vvs.valimbavaka.feature.user.dto.UpdateUserWDto;
import org.vvs.valimbavaka.feature.user.dto.UserRDto;
import org.vvs.valimbavaka.feature.user.exception.AdminAccountConfigurationException;
import org.vvs.valimbavaka.feature.user.mapper.UserMapper;
import org.vvs.valimbavaka.feature.user.repository.RoleRepository;
import org.vvs.valimbavaka.feature.user.repository.UserRepository;
import org.vvs.valimbavaka.feature.user.service.UserService;
import org.vvs.valimbavaka.security.RefreshTokenStore;
import org.vvs.valimbavaka.shared.dto.PageQuery;
import org.vvs.valimbavaka.shared.dto.PageResponse;
import org.vvs.valimbavaka.shared.dto.SortDirection;

@Service
@Transactional(readOnly = true)
public class UserServiceImpl implements UserService {

    private static final Logger log = LoggerFactory.getLogger(UserServiceImpl.class);

    private static final String RESOURCE_TYPE = "USER";
    private static final String EMAIL_ALREADY_USED = "Un utilisateur avec cet email existe déjà.";
    private static final String OWN_ACCOUNT_DEACTIVATION = "Vous ne pouvez pas désactiver votre propre compte.";
    private static final String OWN_ADMIN_ROLE_REMOVAL =
            "Vous ne pouvez pas retirer votre propre rôle d'administrateur.";
    private static final String LAST_ADMIN_DEACTIVATION = "Le dernier administrateur actif ne peut pas être désactivé.";
    private static final String LAST_ADMIN_ROLE_REMOVAL =
            "Le dernier administrateur actif ne peut pas perdre son rôle.";
    private static final Set<String> SORT_FIELDS = Set.of("createdAt", "email", "firstName", "lastName");

    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final UserMapper userMapper;
    private final PasswordEncoder passwordEncoder;
    private final ReferentialService referentialService;
    private final JournalService journalService;
    private final AuditorAware<UUID> auditorAware;
    private final SellerTermsChanges termsChanges;
    private final RefreshTokenStore refreshTokenStore;

    UserServiceImpl(
            UserRepository userRepository,
            RoleRepository roleRepository,
            UserMapper userMapper,
            PasswordEncoder passwordEncoder,
            ReferentialService referentialService,
            JournalService journalService,
            AuditorAware<UUID> auditorAware,
            SellerTermsChanges termsChanges,
            RefreshTokenStore refreshTokenStore) {
        this.userRepository = userRepository;
        this.roleRepository = roleRepository;
        this.userMapper = userMapper;
        this.passwordEncoder = passwordEncoder;
        this.referentialService = referentialService;
        this.journalService = journalService;
        this.auditorAware = auditorAware;
        this.termsChanges = termsChanges;
        this.refreshTokenStore = refreshTokenStore;
    }

    @Override
    public PageResponse<UserRDto> getUsers(PageQuery query) {
        var pageable = query.toPageable(SORT_FIELDS, "createdAt", SortDirection.DESC);
        return PageResponse.from(
                userRepository.search(query.searchTerm(), pageable).map(userMapper::toRDto));
    }

    @Override
    public PageResponse<UserRDto> getActiveSellers(PageQuery query) {
        var pageable = query.toPageable(SORT_FIELDS, "firstName", SortDirection.ASC);
        return PageResponse.from(userRepository
                .searchActiveByRoleName(RoleName.SELLER, query.searchTerm(), pageable)
                .map(userMapper::toRDto));
    }

    @Override
    public boolean isActiveSeller(UUID userId) {
        return userRepository.isActiveWithRole(userId, RoleName.SELLER);
    }

    @Override
    public boolean isSeller(UUID userId) {
        return userRepository.existsByIdAndRoleName(userId, RoleName.SELLER);
    }

    @Override
    public PageResponse<UserRDto> getActiveDrivers(PageQuery query) {
        var pageable = query.toPageable(SORT_FIELDS, "firstName", SortDirection.ASC);
        return PageResponse.from(userRepository
                .searchActiveByRoleName(RoleName.DELIVERY_DRIVER, query.searchTerm(), pageable)
                .map(userMapper::toRDto));
    }

    @Override
    public boolean isActiveDriver(UUID userId) {
        return userRepository.isActiveWithRole(userId, RoleName.DELIVERY_DRIVER);
    }

    @Override
    public boolean isDriver(UUID userId) {
        return userRepository.existsByIdAndRoleName(userId, RoleName.DELIVERY_DRIVER);
    }

    @Override
    public UserRDto getUserById(UUID userId) {
        return userMapper.toRDto(findUserWithRole(userId));
    }

    @Override
    @Transactional
    public UserRDto createUser(CreateUserWDto request) {
        if (userRepository.existsByEmail(User.normalizeEmail(request.email()))) {
            throw new ConflictException(EMAIL_ALREADY_USED);
        }
        var profile = new UserProfile(request.email(), request.firstName(), request.lastName());
        var terms = sellerTerms(request.salesChannelId(), request.commissionRate(), request.monthlyTarget());
        // L'administrateur connaît ce mot de passe : la personne en choisit un autre à sa première connexion.
        var user = User.createWithTemporaryPassword(
                profile, passwordEncoder.encode(request.password()), findRole(request.roleId()), terms);
        User saved = userRepository.save(user);
        journalService.record(
                JournalAction.CREATE, RESOURCE_TYPE, saved.getId(), "Création de l'utilisateur " + saved.getEmail());
        termsChanges.publishRate(saved.getId(), null, terms);
        log.info("Utilisateur {} créé", saved.getId());
        return userMapper.toRDto(saved);
    }

    @Override
    @Transactional
    public UserRDto updateUser(UUID userId, UpdateUserWDto request) {
        User user = findUserWithRole(userId);
        if (userRepository.existsByEmailAndIdNot(User.normalizeEmail(request.email()), userId)) {
            throw new ConflictException(EMAIL_ALREADY_USED);
        }
        Role role = findRole(request.roleId());
        ensureCanUpdate(user, role, request.active());
        var profile = new UserProfile(request.email(), request.firstName(), request.lastName());
        var terms = sellerTerms(request.salesChannelId(), request.commissionRate(), request.monthlyTarget());
        var changes = UserChanges.between(user, profile, role, terms, request.active());
        var previousRate = user.getCommissionRate();
        user.update(profile, role, terms, request.active());
        if (!request.active()) {
            refreshTokenStore.revokeOtherFamilies(userId, null);
        }
        if (!changes.isEmpty()) {
            var description = "Modification de l'utilisateur %s · %s".formatted(user.getEmail(), changes.describe());
            journalService.record(JournalAction.UPDATE, RESOURCE_TYPE, userId, description);
        }
        termsChanges.publishRate(userId, previousRate, terms);
        return userMapper.toRDto(user);
    }

    @Override
    @Transactional
    public UserRDto setActive(UUID userId, boolean active) {
        User user = findUserWithRole(userId);
        if (user.isActive() == active) {
            return userMapper.toRDto(user);
        }
        if (!active) {
            ensureCanDeactivate(user);
            user.deactivate();
            // Sinon l'ancienne session repartirait dès que le compte est réactivé.
            refreshTokenStore.revokeOtherFamilies(userId, null);
        } else {
            user.activate();
        }
        String action = active ? "Activation" : "Désactivation";
        journalService.record(
                JournalAction.UPDATE, RESOURCE_TYPE, userId, action + " de l'utilisateur " + user.getEmail());
        log.info("Utilisateur {} {}", userId, active ? "activé" : "désactivé");
        return userMapper.toRDto(user);
    }

    @Override
    @Transactional
    public boolean createInitialAdministratorIfMissing(AdminAccountProperties account) {
        if (userRepository.existsByRoleName(RoleName.ADMIN)) {
            return false;
        }
        var violations = account.violations();
        if (!violations.isEmpty()) {
            throw new AdminAccountConfigurationException("Aucun administrateur en base : renseigner les variables "
                    + "d'environnement du premier compte. " + String.join(" ; ", violations));
        }
        // Champs non null : garanti par violations() ci-dessus.
        var profile = new UserProfile(
                Objects.requireNonNull(account.email()),
                Objects.requireNonNull(account.firstName()),
                Objects.requireNonNull(account.lastName()));
        var passwordHash = Objects.requireNonNull(passwordEncoder.encode(Objects.requireNonNull(account.password())));
        var administrator = User.createWithTemporaryPassword(
                profile,
                passwordHash,
                roleRepository
                        .findByName(RoleName.ADMIN)
                        .orElseThrow(() -> new AdminAccountConfigurationException(
                                "Rôle ADMIN absent : vérifier les migrations Liquibase")));
        User saved = userRepository.save(administrator);
        log.info("Administrateur initial {} créé, changement de mot de passe requis", saved.getId());
        return true;
    }

    @Override
    @Transactional
    public void changeOwnPassword(UUID userId, String currentPassword, String newPassword) {
        User user = userRepository.findById(userId).orElseThrow(() -> userNotFound(userId));
        if (!passwordEncoder.matches(currentPassword, user.getPasswordHash())) {
            throw new BusinessException("Le mot de passe actuel est incorrect.");
        }
        if (passwordEncoder.matches(newPassword, user.getPasswordHash())) {
            throw new BusinessException("Le nouveau mot de passe doit être différent de l'actuel.");
        }
        user.changePassword(Objects.requireNonNull(passwordEncoder.encode(newPassword)));
        journalService.record(
                JournalAction.UPDATE,
                RESOURCE_TYPE,
                userId,
                "Changement du mot de passe de l'utilisateur " + user.getEmail());
        log.info("Mot de passe de l'utilisateur {} changé", userId);
    }

    private User findUserWithRole(UUID userId) {
        return userRepository.findByIdWithRole(userId).orElseThrow(() -> userNotFound(userId));
    }

    /** Le PUT applique les mêmes garde-fous que le PATCH de statut (AUTH-04). */
    private void ensureCanUpdate(User user, Role newRole, boolean active) {
        boolean deactivated = user.isActive() && !active;
        boolean demoted = isAdministrator(user.getRole()) && !isAdministrator(newRole);
        if (deactivated) {
            ensureCanDeactivate(user);
        } else if (demoted) {
            ensureIsNotOwnAccount(user, OWN_ADMIN_ROLE_REMOVAL);
            ensureAnotherActiveAdministrator(user, LAST_ADMIN_ROLE_REMOVAL);
        }
    }

    private void ensureCanDeactivate(User user) {
        ensureIsNotOwnAccount(user, OWN_ACCOUNT_DEACTIVATION);
        if (isAdministrator(user.getRole())) {
            ensureAnotherActiveAdministrator(user, LAST_ADMIN_DEACTIVATION);
        }
    }

    private void ensureIsNotOwnAccount(User user, String message) {
        if (auditorAware.getCurrentAuditor().filter(user.getId()::equals).isPresent()) {
            throw new BusinessException(message);
        }
    }

    /**
     * Verrouille les administrateurs actifs le temps de la transaction : deux retraits simultanés ne peuvent pas
     * laisser l'application sans administrateur.
     */
    private void ensureAnotherActiveAdministrator(User user, String message) {
        boolean anotherActive = userRepository.findActiveByRoleNameForUpdate(RoleName.ADMIN).stream()
                .anyMatch(administrator -> !administrator.getId().equals(user.getId()));
        if (user.isActive() && !anotherActive) {
            throw new BusinessException(message);
        }
    }

    private static boolean isAdministrator(Role role) {
        return role.getName() == RoleName.ADMIN;
    }

    private Role findRole(UUID roleId) {
        return roleRepository.findById(roleId).orElseThrow(() -> new NotFoundException("Rôle introuvable : " + roleId));
    }

    private SellerTerms sellerTerms(
            @Nullable UUID salesChannelId, @Nullable BigDecimal commissionRate, @Nullable BigDecimal monthlyTarget) {
        if (salesChannelId != null && !referentialService.isActiveSalesChannel(salesChannelId)) {
            throw new BusinessException("Canal de vente introuvable : " + salesChannelId);
        }
        return new SellerTerms(salesChannelId, commissionRate, monthlyTarget);
    }

    private static NotFoundException userNotFound(UUID userId) {
        return new NotFoundException("Utilisateur introuvable : " + userId);
    }
}
