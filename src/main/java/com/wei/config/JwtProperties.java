package com.wei.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * JWT 配置（application.yaml 的 {@code jwt.*}）。
 *
 * @param secret  Base64 编码的签名密钥，来自环境变量 JWT_SECRET，解码后至少 32 字节
 * @param expire  token 有效期（毫秒），默认 1800000 = 30 分钟
 * @param issuer  签发者，写入 iss 并在解析时校验
 */
@ConfigurationProperties(prefix = "jwt")
public record JwtProperties(String secret, long expire, String issuer) {
}