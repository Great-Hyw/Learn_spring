package com.wei;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

/**
 * 应用入口。
 *
 * <p>相比原始代码显式声明：
 * <ul>
 *   <li>{@code @MapperScan}：集中扫描 MyBatis Mapper，避免每个接口逐个写 @Mapper；</li>
 *   <li>{@code @ConfigurationPropertiesScan}：启用类型安全的配置绑定（JWT/OSS/Turnstile）。</li>
 * </ul>
 */
@SpringBootApplication
@MapperScan("com.wei.mapper")
@ConfigurationPropertiesScan("com.wei.config")
public class DemoApplication {

    public static void main(String[] args) {
        SpringApplication.run(DemoApplication.class, args);
    }

}