package com.wei.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * 认证 Cookie 配置（application.yaml 的 {@code auth.cookie.*}）。
 *
 * <p>登录/注册成功后 JWT 不再放在响应体里返回，而是写入 HttpOnly Cookie，
 * 避免前端 JS（以及 XSS 注入的脚本）直接读取 token。
 *
 * @param name     Cookie 名称，默认 {@code token}
 * @param secure   是否只允许 HTTPS 传输；生产必须 true，本地 HTTP 调试用 false
 * @param sameSite SameSite 策略；同站部署用 Lax，跨站前后端分离且必须带 Cookie 时用 None（此时 secure 必须 true）
 * @param path     Cookie 生效路径，默认 {@code /}
 */
@ConfigurationProperties(prefix = "auth.cookie")
public record AuthCookieProperties(String name, boolean secure, String sameSite, String path) {

    public AuthCookieProperties {
        name = (name == null || name.isBlank()) ? "token" : name;
        sameSite = (sameSite == null || sameSite.isBlank()) ? "Lax" : sameSite;
        path = (path == null || path.isBlank()) ? "/" : path;
    }
}