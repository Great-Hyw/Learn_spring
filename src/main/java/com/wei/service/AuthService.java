package com.wei.service;

import com.wei.dto.LoginRequest;
import com.wei.dto.LoginResponse;
import com.wei.dto.RegisterRequest;
import com.wei.dto.UserInfo;
import com.wei.dto.WelcomeRequest;

/**
 * 认证相关业务：登录 / 注册 / 当前用户资料 / 兼容用 welcome。
 *
 * <p>所有业务校验（账号格式、密码长度、重复账号、人机验证）都在实现类中完成，
 * 违规时抛 BizException（HTTP 状态码与业务 code 一致），由全局异常处理器统一输出。
 */
public interface AuthService {

    /** 登录：账号不存在与密码错误返回同一文案，避免账号枚举。 */
    LoginResponse login(LoginRequest request);

    /** 注册：成功返回已签发 token 的登录结果（HTTP 201）。 */
    LoginResponse register(RegisterRequest request);

    /** 当前登录用户资料（用户 id 只从 token 解析）。 */
    UserInfo getProfile();

    /** /welcome 兼容接口：仅在 Turnstile 开启且带 rtoken 时校验。 */
    void welcome(WelcomeRequest request);
}