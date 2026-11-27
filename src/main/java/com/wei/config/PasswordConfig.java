package com.wei.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

/**
 * 密码加密配置。
 *
 * <p>使用 BCrypt（自带随机盐、不可逆），强度 12 与原始实现保持一致：
 * 强度提升会增加单次哈希耗时，这里不做改动以兼容已有用户密码与现有测试。
 * 明文密码只存在于请求内存中，入库前一律 encode，校验一律 matches。
 */
@Configuration
public class PasswordConfig {

    /** 密码编码器 Bean，AuthService / UserService 构造器注入。 */
    @Bean
    public BCryptPasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder(12);
    }
}