package org.vvs.valimbavaka.security;

import org.springframework.security.core.context.SecurityContextHolder;

/**
 * Permissions of the signed-in user, for a rule that depends on the content of the request: the access to an endpoint
 * stays declared with {@code @HasPermission}.
 */
public final class CurrentPermissions {

    private CurrentPermissions() {}

    /** False when nobody is signed in. */
    public static boolean has(String permission) {
        var authentication = SecurityContextHolder.getContext().getAuthentication();
        return authentication != null
                && authentication.getAuthorities().stream()
                        .anyMatch(authority -> permission.equals(authority.getAuthority()));
    }
}
