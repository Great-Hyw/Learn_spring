package com.wei.controller;

import com.wei.common.Result;
import com.wei.config.AuthCookieProperties;
import com.wei.config.JwtProperties;
import com.wei.dto.LoginData;
import com.wei.dto.LoginRequest;
import com.wei.dto.LoginResponse;
import com.wei.dto.RegisterRequest;
import com.wei.dto.UserInfo;
import com.wei.service.AuthService;
import com.wei.util.TokenCookie;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.web.MockHttpServletResponse;
import tools.jackson.databind.json.JsonMapper;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * 认证控制器单元测试：验证“token 只进 HttpOnly Cookie、绝不进响应体”。
 * 不启动 Spring 容器，AuthService 用 Mockito 打桩。
 */
class AuthControllerTest {

    private final AuthService authService = mock(AuthService.class);

    private final AuthController controller = new AuthController(authService,
            new TokenCookie(new AuthCookieProperties("token", false, "Lax", "/"),
                    new JwtProperties("unused", 1_800_000L, "wei-demo")));

    private final JsonMapper mapper = JsonMapper.builder().build();

    private static final UserInfo USER = new UserInfo(1, "13800138000", "测试用户", "", LocalDateTime.now());

    @Test
    void 登录成功token只写入Cookie响应体不含token() throws Exception {
        when(authService.login(any())).thenReturn(new LoginResponse("jwt-token", USER));
        MockHttpServletResponse response = new MockHttpServletResponse();

        ResponseEntity<Result> entity = controller.login(
                new LoginRequest("13800138000", "secret123", null), response);

        assertEquals(200, entity.getStatusCode().value());
        String setCookie = response.getHeader(HttpHeaders.SET_COOKIE);
        assertTrue(setCookie.contains("token=jwt-token"), setCookie);
        assertTrue(setCookie.contains("HttpOnly"), setCookie);

        Object data = entity.getBody().getData();
        assertTrue(data instanceof LoginData, "data 必须是 LoginData");
        assertEquals(USER, ((LoginData) data).user());

        String json = mapper.writeValueAsString(entity.getBody());
        assertFalse(json.contains("jwt-token"), "响应体不得出现 token: " + json);
        assertFalse(json.contains("\"token\""), "响应体不得有 token 字段: " + json);
        assertTrue(json.contains("userName"), json);
    }

    @Test
    void 注册成功返回201并写入Cookie() throws Exception {
        when(authService.register(any())).thenReturn(new LoginResponse("register-token", USER));
        MockHttpServletResponse response = new MockHttpServletResponse();

        ResponseEntity<Result> entity = controller.register(
                new RegisterRequest("13900139000", "secret123", "新用户", null), response);

        assertEquals(201, entity.getStatusCode().value());
        assertTrue(response.getHeader(HttpHeaders.SET_COOKIE).contains("token=register-token"));
        assertTrue(entity.getBody().getData() instanceof LoginData);
        assertFalse(mapper.writeValueAsString(entity.getBody()).contains("register-token"));
    }
}