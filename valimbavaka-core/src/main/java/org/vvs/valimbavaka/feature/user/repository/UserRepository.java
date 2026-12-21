package org.vvs.valimbavaka.feature.user.repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import jakarta.persistence.LockModeType;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

import org.vvs.valimbavaka.feature.user.domain.RoleName;
import org.vvs.valimbavaka.feature.user.domain.User;

public interface UserRepository extends JpaRepository<User, UUID> {

    @Query("select u from User u join fetch u.role where u.id = :userId")
    Optional<User> findByIdWithRole(UUID userId);

    /** Chargement pour l'authentification : rôle et permissions en une requête (pas de N+1). */
    @Query("""
            select distinct u from User u join fetch u.role r left join fetch r.permissions
            where u.email = :email
            """)
    Optional<User> findByEmailWithRoleAndPermissions(String email);

    @Query("""
            select distinct u from User u join fetch u.role r left join fetch r.permissions
            where u.id = :userId
            """)
    Optional<User> findByIdWithRoleAndPermissions(UUID userId);

    /** Recherche insensible à la casse sur email, prénom et nom ; {@code search} vide = tout. */
    @Query(value = """
            select u from User u join fetch u.role
            where lower(u.email) like lower(concat('%', :search, '%'))
               or lower(u.firstName) like lower(concat('%', :search, '%'))
               or lower(u.lastName) like lower(concat('%', :search, '%'))
            """, countQuery = """
            select count(u) from User u
            where lower(u.email) like lower(concat('%', :search, '%'))
               or lower(u.firstName) like lower(concat('%', :search, '%'))
               or lower(u.lastName) like lower(concat('%', :search, '%'))
            """)
    Page<User> search(String search, Pageable pageable);

    /** Active accounts of one role, searched on first and last name (production operators, PRD-01). */
    @Query(value = """
            select u from User u join fetch u.role r
            where r.name = :roleName and u.active = true
              and (lower(u.firstName) like lower(concat('%', :search, '%'))
                   or lower(u.lastName) like lower(concat('%', :search, '%')))
            """, countQuery = """
            select count(u) from User u
            where u.role.name = :roleName and u.active = true
              and (lower(u.firstName) like lower(concat('%', :search, '%'))
                   or lower(u.lastName) like lower(concat('%', :search, '%')))
            """)
    Page<User> searchActiveByRoleName(RoleName roleName, String search, Pageable pageable);

    @Query("""
            select case when count(u) > 0 then true else false end from User u
            where u.id = :userId and u.active = true and u.role.name = :roleName
            """)
    boolean isActiveWithRole(UUID userId, RoleName roleName);

    boolean existsByIdAndRoleName(UUID userId, RoleName roleName);

    boolean existsByEmail(String email);

    boolean existsByEmailAndIdNot(String email, UUID id);

    boolean existsByRoleName(RoleName roleName);

    /** Comptes actifs du rôle, verrouillés en écriture jusqu'à la fin de la transaction (garde-fous AUTH-04). */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select u from User u where u.role.name = :roleName and u.active = true")
    List<User> findActiveByRoleNameForUpdate(RoleName roleName);
}
