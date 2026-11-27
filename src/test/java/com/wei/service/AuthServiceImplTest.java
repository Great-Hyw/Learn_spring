package com.wei.service;

import com.wei.dto.LoginRequest;
import com.wei.dto.LoginResponse;
import com.wei.exception.BizException;
import com.wei.mapper.UserMapper;
import com.wei.pojo.User;
import com.wei.util.JwtUtil;
import com.wei.util.TurnstileClient;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * 登录流程测试（重点覆盖人机验证与防账号枚举）。
 *
 * <p>规范要点：
 * <ul>
 *   <li>前端登录时携带 {@code rtoken}，启用 Turnstile 后必须先验人机再查账号；</li>
 *   <li>账号不存在与密码错误必须返回同一文案「账号或密码错误」，防账号枚举；</li>
 *   <li>成功时签发 token 并返回 {token,user}，user 不含 password。</li>
 * </ul>
 */
class AuthServiceImplTest {

    private UserMapper userMapper;
    private JwtUtil jwtUtil;
    private BCryptPasswordEncoder passwordEncoder;
    private TurnstileClient turnstileClient;
    private AuthServiceImpl authService;

    @BeforeEach
    void setUp() {
        userMapper = mock(UserMapper.class);
        jwtUtil = mock(JwtUtil.class);
        passwordEncoder = mock(BCryptPasswordEncoder.class);
        turnstileClient = mock(TurnstileClient.class);
        authService = new AuthServiceImpl(userMapper, jwtUtil, passwordEncoder, turnstileClient);
    }

    @Test
    void loginFailsWhenTurnstileRejectedWithoutTouchingDatabase() {
        when(turnstileClient.verify("bad-token")).thenReturn(false);

        BizException e = assertThrows(BizException.class,
                () -> authService.login(new LoginRequest("13800138000", "secret123", "bad-token")));

        assertEquals(400, e.getCode());
        assertEquals("人机验证失败，请重试", e.getMessage());
        // 人机验证失败时绝不能继续查库/比对密码，避免验证码被绕过用于撞库
        verifyNoInteractions(userMapper);
        verifyNoInteractions(passwordEncoder);
    }

    @Test
    void loginExtractsRtokenFromVueRefObject() {
        when(turnstileClient.verify("ref-token")).thenReturn(false);

        // 兼容前端把 Vue ref 对象整体提交：{"_value": "ref-token"}
        assertThrows(BizException.class, () -> authService.login(
                new LoginRequest("13800138000", "secret123", Map.of("_value", "ref-token"))));

        verify(turnstileClient).verify("ref-token");
    }

    @Test
    void unknownAccountAndWrongPasswordShareSameMessage() {
        when(turnstileClient.verify(any())).thenReturn(true);
        when(userMapper.findByUserName("13800138000")).thenReturn(null);

        BizException unknown = assertThrows(BizException.class,
                () -> authService.login(new LoginRequest("13800138000", "secret123", "ok")));
        assertEquals(400, unknown.getCode());
        assertEquals("账号或密码错误", unknown.getMessage());

        User existing = new User();
        existing.setId(1);
        existing.setUserName("13800138000");
        existing.setPassword("$2a$12$stored-hash");
        when(userMapper.findByUserName("13800138000")).thenReturn(existing);
        when(passwordEncoder.matches("secret123", existing.getPassword())).thenReturn(false);

        BizException wrongPassword = assertThrows(BizException.class,
                () -> authService.login(new LoginRequest("13800138000", "secret123", "ok")));
        assertEquals(400, wrongPassword.getCode());
        assertEquals("账号或密码错误", wrongPassword.getMessage());
        verify(jwtUtil, never()).createToken(any(), anyString());
    }

    @Test
    void successfulLoginSignsTokenAndHidesPassword() {
        when(turnstileClient.verify("ok")).thenReturn(true);
        User existing = new User();
        existing.setId(7);
        existing.setUserName("13800138000");
        existing.setPassword("$2a$12$stored-hash");
        existing.setNickName("测试用户");
        when(userMapper.findByUserName("13800138000")).thenReturn(existing);
        when(passwordEncoder.matches("secret123", existing.getPassword())).thenReturn(true);
        when(jwtUtil.createToken(7, "13800138000")).thenReturn("signed-jwt");

        LoginResponse response = authService.login(new LoginRequest("13800138000", "secret123", "ok"));

        assertEquals("signed-jwt", response.token());
        assertEquals(7, response.user().id());
        assertEquals("13800138000", response.user().userName());
        verify(jwtUtil).createToken(7, "13800138000");
    }
}