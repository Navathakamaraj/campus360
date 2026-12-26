package com.campus360.security;

import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

import java.util.Collection;
import java.util.List;

public class AuthenticatedPrincipal implements UserDetails {

    public enum Scope { STAFF, PORTAL }

    private final Scope scope;
    private final Long userId;
    private final String email;
    private final String name;
    private final String userType;
    private final String passwordHash;
    private final boolean active;
    private final List<SimpleGrantedAuthority> authorities;

    public AuthenticatedPrincipal(Scope scope, Long userId, String email, String name, String userType,
                                  String passwordHash, boolean active, List<String> roles) {
        this.scope = scope;
        this.userId = userId;
        this.email = email;
        this.name = name;
        this.userType = userType;
        this.passwordHash = passwordHash != null ? passwordHash : "";
        this.active = active;
        this.authorities = roles.stream().map(SimpleGrantedAuthority::new).toList();
    }

    public static AuthenticatedPrincipal forPortal(String email) {
        return new AuthenticatedPrincipal(Scope.PORTAL, null, email, email, "APPLICANT", "", true, List.of("ROLE_APPLICANT"));
    }

    public Scope getScope() { return scope; }
    public Long getUserId() { return userId; }
    public String getEmail() { return email; }
    public String getName() { return name; }
    public String getUserType() { return userType; }
    public boolean isStaff() { return scope == Scope.STAFF; }
    public boolean isPortal() { return scope == Scope.PORTAL; }

    @Override public Collection<? extends GrantedAuthority> getAuthorities() { return authorities; }
    @Override public String getPassword() { return passwordHash; }
    @Override public String getUsername() { return email; }
    @Override public boolean isAccountNonExpired() { return true; }
    @Override public boolean isAccountNonLocked() { return true; }
    @Override public boolean isCredentialsNonExpired() { return true; }
    @Override public boolean isEnabled() { return active; }
}
