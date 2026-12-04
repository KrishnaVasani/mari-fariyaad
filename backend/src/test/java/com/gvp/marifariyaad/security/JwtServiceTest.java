package com.gvp.marifariyaad.security;

import com.gvp.marifariyaad.entity.Role;
import com.gvp.marifariyaad.entity.User;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import static org.junit.jupiter.api.Assertions.*;

class JwtServiceTest {

    private JwtService jwtService;
    private User sampleUser;

    @BeforeEach
    void setUp() {
        jwtService = new JwtService();
        ReflectionTestUtils.setField(jwtService, "configuredSecret", "mari-fariyaad-unit-test-secret-key-2026");
        ReflectionTestUtils.setField(jwtService, "expirationMs", 3600_000L);
        ReflectionTestUtils.setField(jwtService, "rememberMeExpirationMs", 86400_000L);
        jwtService.init();

        sampleUser = User.builder()
                .id(1L)
                .fullName("Ramesh Patel")
                .email("ramesh@gujaratvidyapith.org")
                .role(Role.USER)
                .campusRole("Student")
                .build();
    }

    @Test
    void generateAndValidateToken_succeeds() {
        String token = jwtService.generateToken(sampleUser, false);
        assertNotNull(token);
        assertTrue(jwtService.isTokenValid(token));
        assertEquals("ramesh@gujaratvidyapith.org", jwtService.extractEmail(token));
    }

    @Test
    void tamperedToken_isRejected() {
        String token = jwtService.generateToken(sampleUser, false);
        String tampered = token.substring(0, token.length() - 4) + "abcd";
        assertFalse(jwtService.isTokenValid(tampered));
    }

    @Test
    void expiredToken_isRejected() {
        ReflectionTestUtils.setField(jwtService, "expirationMs", -1000L);
        String token = jwtService.generateToken(sampleUser, false);
        assertFalse(jwtService.isTokenValid(token));
    }
}

