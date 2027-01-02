package com.travelplanner.travel_planner_backend.service.serviceimpl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;
import java.util.Date;
import javax.crypto.SecretKey;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

class JwtServiceImplTest {

    private static final String TEST_SECRET =
            "dGVzdC1qd3Qtc2VjcmV0LWtleS1mb3ItdW5pdC10ZXN0cy0yMDI3LTAxMjM0NTY3";
    private static final String OTHER_SECRET =
            "YW5vdGhlci10ZXN0LXNlY3JldC1rZXktZm9yLXVuaXQtdGVzdHMtMjAyNy05ODc2";

    private JwtServiceImpl jwtService;

    @BeforeEach
    void setUp() {
        jwtService = new JwtServiceImpl();
        ReflectionTestUtils.setField(jwtService, "secretKey", TEST_SECRET);
        ReflectionTestUtils.setField(jwtService, "jwtExpiration", 3_600_000L);
    }

    @Test
    void generatesAndValidatesValidToken() {
        String token = jwtService.generateToken("user@example.com", "CUSTOMER");

        assertEquals("user@example.com", jwtService.extractEmail(token));
        assertTrue(jwtService.isTokenValid(token, "user@example.com"));
        assertFalse(jwtService.isTokenValid(token, "other@example.com"));
    }

    @Test
    void rejectsTamperedToken() {
        String token = jwtService.generateToken("user@example.com", "CUSTOMER");
        String[] parts = token.split("\\.");
        char lastChar = parts[2].charAt(parts[2].length() - 1);
        char replacement = lastChar == 'A' ? 'B' : 'A';
        String tampered = parts[0] + "." + parts[1] + "."
                + parts[2].substring(0, parts[2].length() - 1) + replacement;

        assertFalse(jwtService.isTokenValid(tampered, "user@example.com"));
        assertThrows(Exception.class, () -> jwtService.extractEmail(tampered));
    }

    @Test
    void rejectsTokenSignedWithDifferentSecret() {
        SecretKey otherKey = Keys.hmacShaKeyFor(Decoders.BASE64.decode(OTHER_SECRET));
        Date now = new Date();
        String foreignToken = Jwts.builder()
                .subject("user@example.com")
                .claim("role", "ADMIN")
                .issuedAt(now)
                .expiration(new Date(now.getTime() + 3_600_000L))
                .signWith(otherKey)
                .compact();

        assertFalse(jwtService.isTokenValid(foreignToken, "user@example.com"));
        assertThrows(Exception.class, () -> jwtService.extractEmail(foreignToken));
    }

    @Test
    void rejectsMalformedOrBlankToken() {
        assertFalse(jwtService.isTokenValid("not-a-valid-jwt", "user@example.com"));
        assertFalse(jwtService.isTokenValid("", "user@example.com"));
        assertFalse(jwtService.isTokenValid(null, "user@example.com"));
    }

    @Test
    void rejectsExpiredToken() {
        JwtServiceImpl expiredJwtService = new JwtServiceImpl();
        ReflectionTestUtils.setField(expiredJwtService, "secretKey", TEST_SECRET);
        ReflectionTestUtils.setField(expiredJwtService, "jwtExpiration", -1_000L);

        String expiredToken = expiredJwtService.generateToken("user@example.com", "CUSTOMER");

        assertFalse(jwtService.isTokenValid(expiredToken, "user@example.com"));
    }
}
