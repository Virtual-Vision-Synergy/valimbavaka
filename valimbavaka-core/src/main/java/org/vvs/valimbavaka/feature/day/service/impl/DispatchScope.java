package org.vvs.valimbavaka.feature.day.service.impl;

import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

/**
 * Where the signed-in user may send the morning stock: everywhere with {@code days.dispatch-all} (administrator),
 * only to the store otherwise (seller).
 */
@Component
class DispatchScope {

    static final String STORE_CODE = "STORE";
    static final String DISPATCH_ALL = "days.dispatch-all";

    boolean storeOnly() {
        var authentication = SecurityContextHolder.getContext().getAuthentication();
        return authentication == null
                || authentication.getAuthorities().stream()
                        .noneMatch(authority -> DISPATCH_ALL.equals(authority.getAuthority()));
    }
}
