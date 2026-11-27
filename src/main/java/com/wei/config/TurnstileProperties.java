package com.wei.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Cloudflare Turnstile 人机验证配置（application.yaml 的 {@code turnstile.*}）。
 *
 * <p>是否强制校验由 {@code turnstile.enabled} 控制，默认关闭：
 * 接口规范只要求用户名/密码，Turnstile 属于可选的防刷增强。
 * 开启后，登录/注册/欢迎接口若携带 {@code rtoken} 则调用 Cloudflare siteverify 校验。
 *
 * @param enabled   是否启用校验
 * @param secretKey Turnstile 私钥（环境变量 CF_SITEKEY），注意不是前端 site key
 * @param verifyUrl 校验地址，默认 Cloudflare 官方接口
 */
@ConfigurationProperties(prefix = "turnstile")
public record TurnstileProperties(boolean enabled, String secretKey, String verifyUrl) {
}