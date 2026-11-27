package com.wei.util;

import com.wei.config.JwtProperties;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import org.junit.jupiter.api.Test;

import java.util.Base64;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * JWT 单元测试：签发/解析往返、userId 还原、篡改与错误签发者都必须拒绝。
 * 不依赖 Spring 容器与数据库，可离线执行。
 */
class JwtUtilTest {

    private static final String TEST_SECRET = Base64.getEncoder().encodeToString(fill((byte) 'A', 64));

    private static JwtUtil newJwtUtil(String issuer) {
        return new JwtUtil(new JwtProperties(TEST_SECRET, 1_800_000L, issuer));
    }

    private static byte[] fill(byte value, int length) {
        byte[] bytes = new byte[length];
        java.util.Arrays.fill(bytes, value);
        return bytes;
    }

    @Test
    void createAndParseToken() {
        JwtUtil jwtUtil = newJwtUtil("wei-demo");

        String token = jwtUtil.createToken(42, "alice@example.com");
        assertNotNull(token);

        Claims claims = jwtUtil.parseToken(token);
        assertEquals(42, jwtUtil.getUserId(claims));
        assertEquals("alice@example.com", claims.getSubject());
        assertEquals("wei-demo", claims.getIssuer());
        assertNotNull(claims.getId(), "必须携带 jti，便于审计");
        assertTrue(claims.getExpiration().getTime() > System.currentTimeMillis());
    }

    @Test
    void rejectTokenFromAnotherIssuer() {
        String token = newJwtUtil("evil-issuer").createToken(1, "bob");
        JwtUtil verifier = newJwtUtil("wei-demo");
        assertThrows(JwtException.class, () -> verifier.parseToken(token));
    }

    @Test
    void rejectTamperedToken() {
        JwtUtil jwtUtil = newJwtUtil("wei-demo");
        String token = jwtUtil.createToken(1, "bob");
        String tampered = token.substring(0, token.length() - 2) + "xx";
        assertThrows(RuntimeException.class, () -> jwtUtil.parseToken(tampered));
    }

    @Test
    void rejectWeakSecret() {
        String shortSecret = Base64.getEncoder().encodeToString(new byte[16]);
        JwtProperties properties = new JwtProperties(shortSecret, 1_800_000L, "wei-demo");
        assertThrows(IllegalStateException.class, () -> new JwtUtil(properties));
    }
}