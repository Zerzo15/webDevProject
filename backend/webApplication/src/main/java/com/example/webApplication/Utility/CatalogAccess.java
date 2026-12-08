package com.example.webApplication.Utility;

import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;

/** Decides who may see hidden (inactive or soft-deleted) catalog items. */
public final class CatalogAccess {

    private CatalogAccess() {
    }

    /** True only for signed-in ADMIN or STAFF users. */
    public static boolean canSeeHidden(Authentication authentication) {
        if (authentication == null
                || !authentication.isAuthenticated()
                || authentication instanceof AnonymousAuthenticationToken) {
            return false;
        }
        return authentication.getAuthorities().stream()
            .anyMatch(a -> "ROLE_ADMIN".equals(a.getAuthority())
                || "ROLE_STAFF".equals(a.getAuthority()));
    }
}
