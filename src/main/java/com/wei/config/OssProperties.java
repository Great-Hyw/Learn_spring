package com.wei.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * 阿里云 OSS 配置（application.yaml 的 {@code oss.*}）。
 *
 * <p>凭证只从环境变量读取（ALIYUN_OSS_ACCESS_KEY_ID / ALIYUN_OSS_ACCESS_KEY_SECRET），
 * 严禁写入代码或提交到仓库；未配置时应用仍可启动，仅 /upload 接口返回 500。
 *
 * @param endpoint        访问域名，如 https://oss-cn-beijing.aliyuncs.com
 * @param bucket          Bucket 名称
 * @param region          地域，如 cn-beijing
 * @param accessKeyId     AccessKeyId（环境变量 ALIYUN_OSS_ACCESS_KEY_ID）
 * @param accessKeySecret AccessKeySecret（环境变量 ALIYUN_OSS_ACCESS_KEY_SECRET）
 * @param maxImageSize    图片大小上限（字节），默认 8MB
 */
@ConfigurationProperties(prefix = "oss")
public record OssProperties(
        String endpoint,
        String bucket,
        String region,
        String accessKeyId,
        String accessKeySecret,
        long maxImageSize) {

    public boolean isConfigured() {
        return notBlank(endpoint) && notBlank(bucket) && notBlank(accessKeyId) && notBlank(accessKeySecret);
    }

    private static boolean notBlank(String value) {
        return value != null && !value.isBlank();
    }
}