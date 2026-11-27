package com.wei.dto;

import com.fasterxml.jackson.annotation.JsonAlias;
import jakarta.validation.constraints.NotBlank;

/**
 * 登录请求体。
 *
 * <p>契约 3.1：请求字段名 username；前端实际发送 userName（见前端 LoginView）。
 * 用 {@link JsonAlias} 同时兼容两种写法，避免字段命名差异导致登录直接失败。
 * 空值由 jakarta validation 拦成 400「请输入账号和密码」，业务校验在 Service。
 */
public record LoginRequest(

        @JsonAlias({"username", "user_name"})
        @NotBlank(message = "请输入账号和密码")
        String userName,

        @NotBlank(message = "请输入账号和密码")
        String password,

        /**
         * Cloudflare Turnstile token：前端登录页提交时携带。
         * 声明为 Object 以兼容前端偶尔把 Vue ref 对象整体序列化提交的情况；
         * 未启用 Turnstile 时该字段可缺省（兼容旧客户端）。
         */
        Object rtoken
) {
}