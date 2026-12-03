package com.sehatsetu.util;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import jakarta.annotation.PostConstruct;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Date;
import java.util.HashMap;
import java.util.Map;
import java.util.Properties;

/**
 * Utility component for issuing and validating HMAC-SHA JWT tokens.
 * Reads secret and expiration settings from external configuration (application.properties / environment).
 */
@Component
public class JwtUtil {

    private static volatile SecretKey signingKey;
    private static volatile long expirationTimeMs = 86400000L;

    @Value("${sehatsetu.jwt.secret:}")
    private String configuredSecret;

    @Value("${sehatsetu.jwt.expiration-ms:86400000}")
    private long configuredExpirationMs;

    @PostConstruct
    public void init() {
        String resolved = resolveSecret(configuredSecret);
        signingKey = Keys.hmacShaKeyFor(resolved.getBytes(StandardCharsets.UTF_8));
        expirationTimeMs = configuredExpirationMs > 0 ? configuredExpirationMs : 86400000L;
    }

    private static SecretKey getSigningKey() {
        if (signingKey == null) {
            synchronized (JwtUtil.class) {
                if (signingKey == null) {
                    String resolved = resolveSecret(null);
                    signingKey = Keys.hmacShaKeyFor(resolved.getBytes(StandardCharsets.UTF_8));
                }
            }
        }
        return signingKey;
    }

    /**
     * Resolves JWT secret from Spring configuration, environment variable, or classpath application.properties.
     * Ensures no secret literal is embedded in Java source code.
     */
    private static String resolveSecret(String springSecret) {
        String candidate = extractUsableValue(springSecret);
        if (candidate == null) {
            candidate = extractUsableValue(System.getenv("SEHATSETU_JWT_SECRET"));
        }
        if (candidate == null) {
            candidate = loadSecretFromPropertiesFile();
        }
        if (candidate == null || candidate.length() < 32) {
            throw new IllegalStateException(
                    "JWT secret is missing or shorter than 32 characters. Configure 'sehatsetu.jwt.secret' in application.properties or set SEHATSETU_JWT_SECRET.");
        }
        return candidate;
    }

    private static String extractUsableValue(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        String trimmed = raw.trim();
        // Resolve Spring-style ${ENV_VAR:default} placeholder when read directly by unit tests outside Spring
        if (trimmed.startsWith("${") && trimmed.endsWith("}")) {
            String inner = trimmed.substring(2, trimmed.length() - 1);
            int colonIdx = inner.indexOf(':');
            if (colonIdx > 0) {
                String envName = inner.substring(0, colonIdx).trim();
                String envVal = System.getenv(envName);
                return (envVal != null && !envVal.isBlank()) ? envVal.trim() : inner.substring(colonIdx + 1).trim();
            }
            String envVal = System.getenv(inner.trim());
            return (envVal != null && !envVal.isBlank()) ? envVal.trim() : null;
        }
        return trimmed;
    }

    private static String loadSecretFromPropertiesFile() {
        Properties props = new Properties();
        try (InputStream is = JwtUtil.class.getClassLoader().getResourceAsStream("application.properties")) {
            if (is != null) {
                props.load(is);
                String propSecret = extractUsableValue(props.getProperty("sehatsetu.jwt.secret"));
                String expProp = extractUsableValue(props.getProperty("sehatsetu.jwt.expiration-ms"));
                if (expProp != null) {
                    try {
                        expirationTimeMs = Long.parseLong(expProp);
                    } catch (NumberFormatException ignored) {
                    }
                }
                return propSecret;
            }
        } catch (IOException ignored) {
        }
        return null;
    }

    public static String generateToken(Long userId, String email, String role) {
        Map<String, Object> claims = new HashMap<>();
        claims.put("user_id", userId);
        claims.put("email", email);
        claims.put("role", role);

        return Jwts.builder()
                .claims(claims)
                .subject(email)
                .issuedAt(new Date())
                .expiration(new Date(System.currentTimeMillis() + expirationTimeMs))
                .signWith(getSigningKey())
                .compact();
    }

    public static Claims parseToken(String token) {
        try {
            if (token != null && token.startsWith("Bearer ")) {
                token = token.substring(7);
            }
            if (token == null || token.isBlank()) {
                return null;
            }
            return Jwts.parser()
                    .verifyWith(getSigningKey())
                    .build()
                    .parseSignedClaims(token)
                    .getPayload();
        } catch (Exception e) {
            return null;
        }
    }
}
