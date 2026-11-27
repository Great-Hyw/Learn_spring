package com.wei.controller;

import com.wei.common.ApiPaths;
import com.wei.common.Result;
import com.wei.dto.LoginData;
import com.wei.dto.LoginRequest;
import com.wei.dto.LoginResponse;
import com.wei.dto.RegisterRequest;
import com.wei.dto.WelcomeRequest;
import com.wei.service.AuthService;
import com.wei.util.TokenCookie;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

/**
 * 认证接口（契约 3.1 登录 / 3.2 注册 / 3.3 当前用户 / 3.4 welcome）。
 *
 * <p>路径同时提供裸路径与 /api 前缀两种写法（ApiPaths 双常量），
 * 兼容前端 Vite 代理与直连两种部署方式；返回体一律为 Result{code,message,data}，
 * HTTP 状态码与 code 保持一致：成功 200，注册 201，失败由全局异常处理器给出 400/401/404/500。
 *
 * <p>token 下发方式：JWT 只写入 HttpOnly Cookie（{@link TokenCookie}），响应体 data 仅含
 * {@code user}，不再返回 token 字段。
 */
@Slf4j
@RestController
public class AuthController {

    private final AuthService authService;
    private final TokenCookie tokenCookie;

    public AuthController(AuthService authService, TokenCookie tokenCookie) {
        this.authService = authService;
        this.tokenCookie = tokenCookie;
    }

    /** 登录：成功 200，token 写入 HttpOnly Cookie，data 为 {user}；账号或密码错误 400（统一文案）。 */
    @PostMapping({ApiPaths.AUTH_LOGIN, ApiPaths.AUTH_LOGIN_API})
    public ResponseEntity<Result> login(@Valid @RequestBody LoginRequest request, HttpServletResponse response) {
        LoginResponse login = authService.login(request);
        tokenCookie.write(response, login.token());
        return ResponseEntity.ok(Result.success(new LoginData(login.user())));
    }

    /** 注册：成功 201（创建语义），同样写入 Cookie，前端可直接完成自动登录。 */
    @PostMapping({ApiPaths.AUTH_REGISTER, ApiPaths.AUTH_REGISTER_API})
    public ResponseEntity<Result> register(@Valid @RequestBody RegisterRequest request, HttpServletResponse response) {
        LoginResponse login = authService.register(request);
        tokenCookie.write(response, login.token());
        return ResponseEntity.status(HttpStatus.CREATED).body(Result.success(new LoginData(login.user())));
    }

    /** 当前登录用户资料：用户 id 只从 Cookie/Authorization 里的 token 解析（拦截器已写入 UserContext）。 */
    @GetMapping({ApiPaths.AUTH_PROFILE, ApiPaths.AUTH_PROFILE_API})
    public ResponseEntity<Result> profile() {
        return ResponseEntity.ok(Result.success(authService.getProfile()));
    }

    /**
     * welcome 兼容接口：保留历史路径，成功固定返回 200 + data null；
     * 请求体可缺省（旧前端可能不带 body），仅当 Turnstile 开启且带 rtoken 时才校验。
     */
    @PostMapping({ApiPaths.WELCOME, ApiPaths.WELCOME_API})
    public ResponseEntity<Result> welcome(@Valid @RequestBody(required = false) WelcomeRequest request) {
        authService.welcome(request);
        return ResponseEntity.ok(Result.success());
    }
}