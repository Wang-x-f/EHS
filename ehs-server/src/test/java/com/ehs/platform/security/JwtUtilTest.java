package com.ehs.platform.security;

import io.jsonwebtoken.Claims;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import static org.junit.jupiter.api.Assertions.*;

/** JWT 生成与校验单测 */
class JwtUtilTest {
    private static final String SECRET = "ehs-unit-test-secret-key-at-least-32-bytes-long";

    private JwtUtil util(String secret) {
        JwtUtil u = new JwtUtil();
        ReflectionTestUtils.setField(u, "secret", secret);
        ReflectionTestUtils.setField(u, "expireHours", 1L);
        return u;
    }

    @Test
    void generateAndParseClaims() {
        String token = util(SECRET).generate(1L, 2L, "admin", "admin", "张安全");
        assertNotNull(token);
        Claims claims = util(SECRET).parse(token);
        assertEquals("1", claims.getSubject());
        assertEquals(2L, ((Number) claims.get("tenantId")).longValue());
        assertEquals("admin", claims.get("username"));
        assertEquals("admin", claims.get("roleCode"));
        assertEquals("张安全", claims.get("displayName"));
        assertNotNull(claims.getExpiration());
    }

    @Test
    void rejectsTokenSignedWithDifferentSecret() {
        String token = util(SECRET).generate(1L, 1L, "admin", "admin", "张安全");
        assertThrows(Exception.class,
                () -> util("another-unit-test-secret-key-at-least-32-bytes").parse(token));
    }
}
