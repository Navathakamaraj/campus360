package com.campus360.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.util.Date;
import java.util.List;

@Component
public class JwtTokenProvider {

    private static final Logger log = LoggerFactory.getLogger(JwtTokenProvider.class);

    private final SecretKey key;
    private final long staffExpirationMs;
    private final long portalExpirationMs;

    public JwtTokenProvider(
        @Value("${app.jwt.secret:}") String configuredSecret,
        @Value("${app.jwt.staff-expiration-ms:28800000}") long staffExpirationMs,
        @Value("${app.jwt.portal-expiration-ms:7200000}") long portalExpirationMs
    ) {
        byte[] keyBytes;
        if (configuredSecret == null || configuredSecret.isBlank()) {
            log.warn("JWT_SECRET is not set. Generating an ephemeral runtime signing key (tokens reset on restart). Set JWT_SECRET in production.");
            keyBytes = new byte[64];
            new SecureRandom().nextBytes(keyBytes);
        } else {
            byte[] decoded;
            try {
                decoded = Decoders.BASE64.decode(configuredSecret.trim());
            } catch (Exception e) {
                decoded = configuredSecret.trim().getBytes(StandardCharsets.UTF_8);
            }
            if (decoded.length < 32) {
                throw new IllegalStateException("JWT_SECRET must be at least 32 bytes (256 bits)");
            }
            keyBytes = decoded;
        }
        this.key = Keys.hmacShaKeyFor(keyBytes);
        this.staffExpirationMs = staffExpirationMs;
        this.portalExpirationMs = portalExpirationMs;
    }

    public String createStaffToken(AuthenticatedPrincipal principal) {
        Date now = new Date();
        Date expiry = new Date(now.getTime() + staffExpirationMs);
        List<String> roles = principal.getAuthorities().stream().map(a -> a.getAuthority()).toList();
        return Jwts.builder()
            .subject(principal.getEmail())
            .claim("scope", "STAFF")
            .claim("uid", principal.getUserId())
            .claim("name", principal.getName())
            .claim("userType", principal.getUserType())
            .claim("roles", roles)
            .issuedAt(now)
            .expiration(expiry)
            .signWith(key)
            .compact();
    }

    public String createPortalToken(String email) {
        Date now = new Date();
        Date expiry = new Date(now.getTime() + portalExpirationMs);
        return Jwts.builder()
            .subject(email)
            .claim("scope", "PORTAL")
            .claim("roles", List.of("ROLE_APPLICANT"))
            .issuedAt(now)
            .expiration(expiry)
            .signWith(key)
            .compact();
    }

    public Claims parseClaims(String token) {
        return Jwts.parser()
            .verifyWith(key)
            .build()
            .parseSignedClaims(token)
            .getPayload();
    }

    @SuppressWarnings("unchecked")
    public AuthenticatedPrincipal toPrincipal(Claims claims) {
        String scope = claims.get("scope", String.class);
        String email = claims.getSubject();
        if ("PORTAL".equals(scope)) {
            return AuthenticatedPrincipal.forPortal(email);
        }
        Long uid = claims.get("uid", Number.class) != null ? claims.get("uid", Number.class).longValue() : null;
        String name = claims.get("name", String.class);
        String userType = claims.get("userType", String.class);
        List<String> roles = claims.get("roles", List.class);
        return new AuthenticatedPrincipal(
            AuthenticatedPrincipal.Scope.STAFF,
            uid,
            email,
            name != null ? name : email,
            userType != null ? userType : "ADMIN",
            "",
            true,
            roles != null ? roles : List.of("ROLE_STAFF")
        );
    }
}
