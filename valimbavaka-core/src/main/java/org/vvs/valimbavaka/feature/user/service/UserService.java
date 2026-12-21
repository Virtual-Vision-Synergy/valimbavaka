package org.vvs.valimbavaka.feature.user.service;

import java.util.UUID;

import org.vvs.valimbavaka.feature.user.config.AdminAccountProperties;
import org.vvs.valimbavaka.feature.user.dto.CreateUserWDto;
import org.vvs.valimbavaka.feature.user.dto.UpdateUserWDto;
import org.vvs.valimbavaka.feature.user.dto.UserRDto;
import org.vvs.valimbavaka.shared.dto.PageQuery;
import org.vvs.valimbavaka.shared.dto.PageResponse;

public interface UserService {

    PageResponse<UserRDto> getUsers(PageQuery query);

    UserRDto getUserById(UUID userId);

    /** Active sellers, sorted by first name by default (responsible of a production batch, PRD-01). */
    PageResponse<UserRDto> getActiveSellers(PageQuery query);

    /** True if the account exists, is active and has the seller role. */
    boolean isActiveSeller(UUID userId);

    /**
     * True if the account has the seller role, active or not. To limit what a caller reads: the access token of a seller
     * deactivated since stays valid for a few minutes and must not open the data of her colleagues.
     */
    boolean isSeller(UUID userId);

    /** Active delivery drivers, sorted by first name by default (driver of an order to deliver, LIV-01). */
    PageResponse<UserRDto> getActiveDrivers(PageQuery query);

    /** True if the account exists, is active and has the delivery driver role. */
    boolean isActiveDriver(UUID userId);

    /** True if the account has the delivery driver role, active or not: same use as {@link #isSeller}. */
    boolean isDriver(UUID userId);

    UserRDto createUser(CreateUserWDto request);

    /**
     * Modifie un compte. Mêmes garde-fous que {@link #setActive} : on ne peut ni se désactiver soi-même, ni retirer
     * son propre rôle d'administrateur, ni désactiver ou rétrograder le dernier administrateur actif.
     *
     * @throws org.vvs.valimbavaka.core.exception.BusinessException si l'une de ces règles est enfreinte
     */
    UserRDto updateUser(UUID userId, UpdateUserWDto request);

    /**
     * Active ou désactive un compte (idempotent : aucun effet ni trace si l'état est déjà celui demandé).
     *
     * @throws org.vvs.valimbavaka.core.exception.BusinessException si l'administrateur cible son propre compte ou
     *         désactive le dernier administrateur actif
     */
    UserRDto setActive(UUID userId, boolean active);

    /**
     * Crée le premier administrateur si aucun n'existe (idempotent). Le compte doit changer son mot
     * de passe à la première connexion.
     *
     * @return {@code true} si un compte a été créé
     * @throws org.vvs.valimbavaka.feature.user.exception.AdminAccountConfigurationException si aucun
     *         administrateur n'existe et que la configuration est absente ou invalide
     */
    boolean createInitialAdministratorIfMissing(AdminAccountProperties account);

    /**
     * Change le mot de passe du compte connecté et lève le changement obligatoire (premier administrateur, compte
     * créé avec un mot de passe provisoire). Tracé au journal.
     *
     * @throws org.vvs.valimbavaka.core.exception.BusinessException si le mot de passe actuel est incorrect ou si le
     *         nouveau est identique
     */
    void changeOwnPassword(UUID userId, String currentPassword, String newPassword);
}
