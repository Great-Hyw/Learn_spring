package com.wei.util;

import com.wei.config.AuthCookieProperties;
import com.wei.config.JwtProperties;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * TokenCookie 单元测试：HttpOnly / SameSite / MaxAge 属性、读取优先级与清除。
 * 不依赖 Spring 容器和数据库。
 */
class TokenCookieTest {

    private static final JwtProperties JWT = new JwtProperties("ignored-in-this-test", 1_800_000L, "wei-demo");

    private TokenCookie cookie() {
        return new TokenCookie(new AuthCookieProperties("token", false, "Lax", "/"), JWT);
    }

    @Test
    void 写入响应头包含安全属性且有效期等于token有效期() {
        MockHttpServletResponse response = new MockHttpServletResponse();

        cookie().write(response, "jwt-value");

        String setCookie = response.getHeader(HttpHeaders.SET_COOKIE);
        assertTrue(setCookie.contains("token=jwt-value"), setCookie);
        assertTrue(setCookie.contains("HttpOnly"), setCookie);
        assertTrue(setCookie.contains("Path=/"), setCookie);
        assertTrue(setCookie.contains("Max-Age=1800"), setCookie);
        assertTrue(setCookie.contains("SameSite=Lax"), setCookie);
    }

    @Test
    void 清除时使用MaxAge为零的空值覆盖() {
        MockHttpServletResponse response = new MockHttpServletResponse();

        cookie().clear(response);

        String setCookie = response.getHeader(HttpHeaders.SET_COOKIE);
        assertTrue(setCookie.startsWith("token=;"), setCookie);
        assertTrue(setCookie.contains("Max-Age=0"), setCookie);
        assertTrue(setCookie.contains("HttpOnly"), setCookie);
    }

    @Test
    void 从请求Cookie读取token_没有Cookie时返回null() {
        MockHttpServletRequest withCookie = new MockHttpServletRequest();
        withCookie.setCookies(new Cookie("token", "abc"));
        assertEquals("abc", cookie().read(withCookie));

        MockHttpServletRequest withoutCookie = new MockHttpServletRequest();
        assertNull(cookie().read(withoutCookie));

        MockHttpServletRequest blank = new MockHttpServletRequest();
        blank.setCookies(new Cookie("token", ""));
        assertNull(cookie().read(blank));
    }

    @Test
    void 配置缺省值落为token_Lax_根路径() {
        AuthCookieProperties defaults = new AuthCookieProperties(null, false, null, null);

        assertEquals("token", defaults.name());
        assertEquals("Lax", defaults.sameSite());
        assertEquals("/", defaults.path());
    }
}