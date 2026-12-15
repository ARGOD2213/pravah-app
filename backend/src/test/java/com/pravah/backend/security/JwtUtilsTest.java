package com.pravah.backend.security;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class JwtUtilsTest {

    private static final String SECRET = "test-secret-key-that-is-at-least-32-bytes";

    @Test
    void tokenCarriesEmailAndRole() {
        JwtUtils jwtUtils = new JwtUtils(SECRET, 60_000);

        String token = jwtUtils.generateToken("pavan@example.com", "ROLE_EMPLOYEE");

        assertEquals("pavan@example.com", jwtUtils.extractUsername(token));
        assertEquals("ROLE_EMPLOYEE", jwtUtils.extractRole(token));
        assertTrue(jwtUtils.validateToken(token, "pavan@example.com"));
        assertFalse(jwtUtils.validateToken(token, "someone@example.com"));
    }

    @Test
    void tokenSignedWithAnotherKeyIsRejected() {
        JwtUtils issuer = new JwtUtils("another-secret-key-that-is-32-bytes-long", 60_000);
        JwtUtils verifier = new JwtUtils(SECRET, 60_000);

        String forged = issuer.generateToken("admin@pravah.local", "ROLE_ADMIN");

        assertFalse(verifier.validateToken(forged, "admin@pravah.local"));
    }

    @Test
    void expiredTokenIsRejected() {
        JwtUtils jwtUtils = new JwtUtils(SECRET, -1_000); // already expired when issued

        String token = jwtUtils.generateToken("pavan@example.com", "ROLE_EMPLOYEE");

        assertFalse(jwtUtils.validateToken(token, "pavan@example.com"));
    }

    @Test
    void shortSecretFailsAtStartup() {
        assertThrows(IllegalStateException.class, () -> new JwtUtils("too-short", 60_000));
    }
}
