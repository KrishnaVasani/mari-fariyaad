package com.gvp.marifariyaad.security;

import com.gvp.marifariyaad.entity.User;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import jakarta.annotation.PostConstruct;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Date;

/**
 * Generates and validates HS256 JWT tokens for Mari-Fariyaad authentication.
 */
@Service
@Slf4j
public class JwtService {

    public static final String AUTH_COOKIE_NAME = "MF_TOKEN";

    @Value("${app.jwt.secret:}")
    private String configuredSecret;

    @Value("${app.jwt.expiration-ms:28800000}")
    private long expirationMs;

    @Value("${app.jwt.remember-me-expiration-ms:604800000}")
    private long rememberMeExpirationMs;

    private SecretKey signingKey;

    @PostConstruct
    public void init() {
        if (configuredSecret != null && !configuredSecret.isBlank()) {
            byte[] keyBytes = configuredSecret.trim().getBytes(StandardCharsets.UTF_8);
            if (keyBytes.length < 32) {
                // Derive a fixed 256-bit key deterministically from the configured secret
                try {
                    keyBytes = MessageDigest.getInstance("SHA-256").digest(keyBytes);
                } catch (NoSuchAlgorithmException e) {
                    throw new IllegalStateException("SHA-256 unavailable", e);
                }
            }
            this.signingKey = Keys.hmacShaKeyFor(keyBytes);
            log.info("JWT signing key initialized from configured JWT_SECRET.");
        } else {
            this.signingKey = Jwts.SIG.HS256.key().build();
            log.warn("JWT_SECRET is not configured. Generated an ephemeral HS256 key for this runtime; "
                    + "set JWT_SECRET in .env so tokens survive restarts.");
        }
    }

    public String generateToken(User user, boolean rememberMe) {
        long ttl = rememberMe ? rememberMeExpirationMs : expirationMs;
        Date now = new Date();
        Date expiry = new Date(now.getTime() + ttl);

        return Jwts.builder()
                .subject(user.getEmail())
                .claim("userId", user.getId())
                .claim("role", user.getRole().name())
                .claim("campusRole", user.getCampusRole() != null ? user.getCampusRole() : "Student")
                .claim("fullName", user.getFullName())
                .issuedAt(now)
                .expiration(expiry)
                .signWith(signingKey)
                .compact();
    }

    public long getExpirationSeconds(boolean rememberMe) {
        return (rememberMe ? rememberMeExpirationMs : expirationMs) / 1000L;
    }

    public String extractEmail(String token) {
        return parseClaims(token).getSubject();
    }

    public boolean isTokenValid(String token) {
        try {
            Claims claims = parseClaims(token);
            return claims.getSubject() != null && claims.getExpiration().after(new Date());
        } catch (JwtException | IllegalArgumentException e) {
            return false;
        }
    }

    private Claims parseClaims(String token) {
        return Jwts.parser()
                .verifyWith(signingKey)
                .build()
                .parseSignedClaims(token)
                .getPayload();
    }
}

