package com.wei.interceptor;

import com.wei.config.AuthCookieProperties;
import com.wei.config.JwtProperties;
import com.wei.util.JwtUtil;
import com.wei.util.TokenCookie;
import com.wei.util.UserContext;
import io.jsonwebtoken.Claims;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * 登录拦截器单元测试：Cookie 优先、Bearer 头兜底、401 统一包络并清除 Cookie。
 * JwtUtil 用 Mockito 打桩，不启动 Spring 容器。
 */
class LoginInterceptorTest {

    private final JwtUtil jwtUtil = mock(JwtUtil.class);

    private final LoginInterceptor interceptor = new LoginInterceptor(jwtUtil,
            new TokenCookie(new AuthCookieProperties("token", false, "Lax", "/"),
                    new JwtProperties("unused", 1_800_000L, "wei-demo")));

    @AfterEach
    void cleanContext() {
        UserContext.clear();
    }

    @Test
    void Cookie中的token可直接完成鉴权() throws Exception {
        Claims claims = mock(Claims.class);
        when(jwtUtil.parseToken("cookie-token")).thenReturn(claims);
        when(jwtUtil.getUserId(claims)).thenReturn(7);

        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setCookies(new Cookie("token", "cookie-token"));

        assertTrue(interceptor.preHandle(request, new MockHttpServletResponse(), new Object()));
        assertEquals(7, UserContext.get());
    }

    @Test
    void Cookie缺失时回退Authorization头() throws Exception {
        Claims claims = mock(Claims.class);
        when(jwtUtil.parseToken("header-token")).thenReturn(claims);
        when(jwtUtil.getUserId(claims)).thenReturn(9);

        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader("Authorization", "Bearer header-token");

        assertTrue(interceptor.preHandle(request, new MockHttpServletResponse(), new Object()));
        assertEquals(9, UserContext.get());
    }

    @Test
    void 无凭证时返回401统一包络并清除Cookie() throws Exception {
        MockHttpServletResponse response = new MockHttpServletResponse();

        assertFalse(interceptor.preHandle(new MockHttpServletRequest(), response, new Object()));

        assertEquals(401, response.getStatus());
        assertTrue(response.getContentAsString().contains("\"code\":401"));
        assertTrue(response.getContentAsString().contains("未登录或登录已过期"));
        assertTrue(response.getHeader("Set-Cookie").contains("Max-Age=0"));
    }

    @Test
    void token非法时返回401且身份未写入上下文() throws Exception {
        when(jwtUtil.parseToken("bad")).thenThrow(new RuntimeException("expired"));

        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader("Authorization", "Bearer bad");
        MockHttpServletResponse response = new MockHttpServletResponse();

        assertFalse(interceptor.preHandle(request, response, new Object()));
        assertEquals(401, response.getStatus());
        assertNull(UserContext.get());
    }

    @Test
    void afterCompletion清理线程上下文() throws Exception {
        Claims claims = mock(Claims.class);
        when(jwtUtil.parseToken("t")).thenReturn(claims);
        when(jwtUtil.getUserId(claims)).thenReturn(3);
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader("Authorization", "Bearer t");

        assertTrue(interceptor.preHandle(request, new MockHttpServletResponse(), new Object()));
        assertEquals(3, UserContext.get());

        interceptor.afterCompletion(request, new MockHttpServletResponse(), new Object(), null);
        assertNull(UserContext.get());
    }
}