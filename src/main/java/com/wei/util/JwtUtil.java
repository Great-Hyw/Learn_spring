package com.wei.util;

import com.wei.config.JwtProperties;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.util.Date;
import java.util.UUID;

/**
 * JWT 签发与解析工具（HS256，过期时间 30 分钟）。
 *
 * <p>规范要点：
 * <ul>
 *   <li>密钥来自环境变量 JWT_SECRET（Base64），解码后至少 32 字节；</li>
 *   <li>token 中只放 userId 等非敏感信息，绝不放密码等敏感数据；</li>
 *   <li>携带 iss（签发者）与 jti（唯一 id），便于审计与后续吊销；</li>
 *   <li>解析失败抛 {@link io.jsonwebtoken.JwtException}，由拦截器统一转 401。</li>
 * </ul>
 */
@Component
public class JwtUtil {

    /** 自定义 claim：当前用户 id。 */
    public static final String CLAIM_USER_ID = "userId";

    private final SecretKey key;
    private final long expireMillis;
    private final String issuer;

    public JwtUtil(JwtProperties properties) {
        if (properties.secret() == null || properties.secret().isBlank()) {
            throw new IllegalStateException(
                    "缺少 JWT 密钥：请通过环境变量 JWT_SECRET 提供 Base64 编码的随机字节（至少 32 字节，推荐 64 字节）");
        }
        byte[] keyBytes;
        try {
            keyBytes = Decoders.BASE64.decode(properties.secret());
        } catch (RuntimeException e) {
            throw new IllegalStateException("环境变量 JWT_SECRET 必须是合法的 Base64 字符串", e);
        }
        if (keyBytes.length < 32) {
            throw new IllegalStateException(
                    "环境变量 JWT_SECRET 解码后长度不足：" + keyBytes.length + " 字节，HS256 至少需要 32 字节");
        }
        this.key = Keys.hmacShaKeyFor(keyBytes);
        this.expireMillis = properties.expire();
        this.issuer = properties.issuer();
    }

    /** 签发 token。 */
    public String createToken(Integer userId, String userName) {
        Date now = new Date();
        return Jwts.builder()
                .issuer(issuer)
                .subject(userName)
                .id(UUID.randomUUID().toString())
                .claim(CLAIM_USER_ID, userId)
                .issuedAt(now)
                .expiration(new Date(now.getTime() + expireMillis))
                .signWith(key, Jwts.SIG.HS256)
                .compact();
    }

    /** 校验签名、签发者与有效期，返回 claims；失败抛运行时异常。 */
    public Claims parseToken(String token) {
        return Jwts.parser()
                .verifyWith(key)
                .requireIssuer(issuer)
                .build()
                .parseSignedClaims(token)
                .getPayload();
    }

    /** 从 claims 中安全取出 userId（兼容数字与字符串两种 JSON 表示）。 */
    public Integer getUserId(Claims claims) {
        Object value = claims.get(CLAIM_USER_ID);
        if (value instanceof Number number) {
            return number.intValue();
        }
        if (value instanceof String text && !text.isBlank()) {
            try {
                return Integer.valueOf(text.trim());
            } catch (NumberFormatException ignored) {
                return null;
            }
        }
        return null;
    }
}