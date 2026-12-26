package com.campus360.security;

import com.campus360.exception.ForbiddenException;
import com.campus360.exception.UnauthorizedException;
import com.campus360.validation.ValidationUtils;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

public final class SecurityUtils {

    private SecurityUtils() {}

    public static AuthenticatedPrincipal requireAuthenticated() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !(auth.getPrincipal() instanceof AuthenticatedPrincipal principal)) {
            throw new UnauthorizedException("Authentication required");
        }
        return principal;
    }

    public static AuthenticatedPrincipal requireStaff() {
        AuthenticatedPrincipal p = requireAuthenticated();
        if (!p.isStaff()) {
            throw new ForbiddenException("Staff privileges are required");
        }
        return p;
    }

    public static String requireVerifiedPortalEmail(String requestedEmail) {
        AuthenticatedPrincipal p = requireAuthenticated();
        String normalizedRequested = ValidationUtils.normalizeEmail(requestedEmail);
        if (p.isStaff()) {
            return normalizedRequested;
        }
        String tokenEmail = ValidationUtils.normalizeEmail(p.getEmail());
        if (!normalizedRequested.isEmpty() && !tokenEmail.equals(normalizedRequested)) {
            throw new ForbiddenException("You can only access records for your verified email address");
        }
        return tokenEmail;
    }
}
