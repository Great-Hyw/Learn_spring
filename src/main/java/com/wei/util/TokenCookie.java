package com.wei.util;

import com.wei.config.AuthCookieProperties;
import com.wei.config.JwtProperties;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.stereotype.Component;

import java.time.Duration;

/**
 * JWT 的 Cookie 载体：登录/注册成功后写入 HttpOnly Cookie，登出/改密/401 时清除。
 *
 * <p>为什么用 HttpOnly：
 * <ul>
 *   <li>token 不出现在响应体里，前端 JS 无法读取，XSS 拿不到凭证；</li>
 *   <li>Cookie 由浏览器自动携带，前端 axios 不再需要手动拼 Authorization 头；</li>
 *   <li>配合 SameSite=Lax 还能挡住大部分跨站请求伪造。</li>
 * </ul>
 *
 * <p>兼容策略：拦截器优先读 Cookie，读不到再回退到旧的 {@code Authorization: Bearer} 头，
 * 这样改造期间旧前端/Postman/自动化脚本仍然可用。
 */
@Component
public class TokenCookie {

    private final AuthCookieProperties properties;
    private final long maxAgeMillis;

    public TokenCookie(AuthCookieProperties properties, JwtProperties jwtProperties) {
        this.properties = properties;
        this.maxAgeMillis = jwtProperties.expire();
    }

    /** 登录/注册成功后写入 token Cookie（有效期与 JWT 一致）。 */
    public void write(HttpServletResponse response, String token) {
        response.addHeader(HttpHeaders.SET_COOKIE, build(token, Duration.ofMillis(maxAgeMillis)).toString());
    }

    /** 清除 token Cookie（改密、登录失效时调用）。 */
    public void clear(HttpServletResponse response) {
        response.addHeader(HttpHeaders.SET_COOKIE, build("", Duration.ZERO).toString());
    }

    /** 从请求 Cookie 中读取 token；没有则返回 null。 */
    public String read(HttpServletRequest request) {
        Cookie[] cookies = request.getCookies();
        if (cookies == null) {
            return null;
        }
        for (Cookie cookie : cookies) {
            if (properties.name().equals(cookie.getName())) {
                String value = cookie.getValue();
                return (value == null || value.isBlank()) ? null : value;
            }
        }
        return null;
    }

    private ResponseCookie build(String value, Duration maxAge) {
        return ResponseCookie.from(properties.name(), value)
                .httpOnly(true)
                .secure(properties.secure())
                .path(properties.path())
                .sameSite(properties.sameSite())
                .maxAge(maxAge)
                .build();
    }
}