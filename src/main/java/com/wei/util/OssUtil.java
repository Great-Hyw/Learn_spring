package com.wei.util;

import com.aliyun.oss.ClientBuilderConfiguration;
import com.aliyun.oss.OSS;
import com.aliyun.oss.OSSClientBuilder;
import com.aliyun.oss.OSSException;
import com.aliyun.oss.common.auth.CredentialsProviderFactory;
import com.aliyun.oss.common.comm.SignVersion;
import com.aliyun.oss.model.ObjectMetadata;
import com.aliyun.oss.model.PutObjectRequest;
import com.aliyun.oss.ClientException;
import com.wei.config.OssProperties;
import jakarta.annotation.PreDestroy;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.util.Locale;
import java.util.UUID;

/**
 * 阿里云 OSS 封装：上传图片、删除对象。
 *
 * <p>规范与工程约束（docs/接口规范.md 3.5 / 3.7）：
 * <ul>
 *   <li>凭证只来自 {@link OssProperties}（环境变量注入），不写死、不打印；</li>
 *   <li>未配置（{@link OssProperties#isConfigured()} 为 false）或上传/删除失败时
 *       <b>抛出异常</b>，由全局异常处理转成 500「服务器内部错误」，绝不静默吞掉；</li>
 *   <li>对象 key 按用户隔离：{@code anniversary/u-{userId}/{uuid}.{ext}}，
 *       删除时按 key 精确定位，配合数据库 user_id 校验避免跨用户操作；</li>
 *   <li>删除不存在的对象在 OSS 侧返回成功（幂等），无需额外判断；</li>
 *   <li>禁止直接向标准输出打印或自行打印堆栈，统一用 {@code @Slf4j} 记录。</li>
 * </ul>
 *
 * <p>OSS 客户端线程安全，首次使用时惰性创建并复用，容器关闭时统一 shutdown，
 * 避免每次请求重建连接池。
 */
@Slf4j
@Component
public class OssUtil {

    /** 对象 key 前缀：按用户隔离，形如 anniversary/u-1/xxxx.png。 */
    private static final String KEY_PREFIX = "anniversary/u-";

    private final OssProperties properties;

    /** 惰性创建的 OSS 客户端；未配置时不创建，保证应用仍可启动。 */
    private volatile OSS client;

    public OssUtil(OssProperties properties) {
        this.properties = properties;
    }

    /**
     * 上传结果：url 供前端写入 bgImage，key 供删除接口定位对象。
     *
     * @param url 可公开访问的图片地址
     * @param key OSS 对象 key
     */
    public record UploadedObject(String url, String key) {
    }

    /**
     * 上传图片到 OSS。
     *
     * @param file      前端上传的文件
     * @param userId    当前登录用户 id（来自 token），用于 key 隔离
     * @param extension 经魔数嗅探确认的扩展名（jpg/png/gif/webp）
     * @param mimeType  经魔数嗅探确认的 MIME（写入对象元数据，浏览器可直接展示）
     * @return url + key；失败抛 {@link RuntimeException}（→ 500）
     */
    public UploadedObject upload(MultipartFile file, Integer userId, String extension, String mimeType) {
        OSS oss = client();
        String key = KEY_PREFIX + userId + "/"
                + UUID.randomUUID().toString().replace("-", "")
                + "." + extension.toLowerCase(Locale.ROOT);
        try (InputStream inputStream = file.getInputStream()) {
            // 用嗅探出的真实类型写元数据，不采用前端声明值
            ObjectMetadata metadata = new ObjectMetadata();
            metadata.setContentType(mimeType);
            metadata.setContentLength(file.getSize());
            PutObjectRequest request = new PutObjectRequest(properties.bucket(), key, inputStream, metadata);
            oss.putObject(request);
            String url = buildUrl(key);
            log.info("OSS 上传成功 userId={} key={} size={} contentType={}",
                    userId, key, file.getSize(), mimeType);
            return new UploadedObject(url, key);
        } catch (OSSException e) {
            // OSS 明确拒绝（鉴权、Bucket、限流等）：记录可诊断信息，向上抛为 500
            log.error("OSS 上传失败 key={} errorCode={} requestId={} hostId={}",
                    key, e.getErrorCode(), e.getRequestId(), e.getHostId(), e);
            throw new RuntimeException("OSS 上传失败", e);
        } catch (ClientException e) {
            log.error("OSS 上传客户端异常 key={}", key, e);
            throw new RuntimeException("OSS 上传失败", e);
        } catch (IOException e) {
            log.error("读取上传文件流失败 key={}", key, e);
            throw new RuntimeException("读取上传文件失败", e);
        }
    }

    /**
     * 删除 OSS 对象。
     *
     * <p>OSS 的 deleteObject 对不存在的对象返回 204，天然幂等；
     * 因此这里任何异常都视为真实失败并向上抛出（→ 500），调用方据此<b>不</b>改数据库。
     *
     * @param key OSS 对象 key
     */
    public void delete(String key) {
        OSS oss = client();
        try {
            oss.deleteObject(properties.bucket(), key);
            log.info("OSS 删除成功 key={}", key);
        } catch (OSSException e) {
            log.error("OSS 删除失败 key={} errorCode={} requestId={} hostId={}",
                    key, e.getErrorCode(), e.getRequestId(), e.getHostId(), e);
            throw new RuntimeException("OSS 删除失败", e);
        } catch (ClientException e) {
            log.error("OSS 删除客户端异常 key={}", key, e);
            throw new RuntimeException("OSS 删除失败", e);
        }
    }

    /** 惰性创建 OSS 客户端（双重检查，线程安全）。未配置时抛异常 → 全局 500。 */
    private OSS client() {
        OSS current = client;
        if (current == null) {
            synchronized (this) {
                current = client;
                if (current == null) {
                    current = buildClient();
                    client = current;
                }
            }
        }
        return current;
    }

    private OSS buildClient() {
        if (!properties.isConfigured()) {
            // 规范：凭证缺失不影响应用启动，仅相关接口 500；这里不打印凭证相关内容
            throw new IllegalStateException(
                    "OSS 未配置：请设置 ALIYUN_OSS_ACCESS_KEY_ID / ALIYUN_OSS_ACCESS_KEY_SECRET 等环境变量");
        }
        String endpoint = properties.endpoint().trim();
        ClientBuilderConfiguration clientConfiguration = new ClientBuilderConfiguration();
        clientConfiguration.setSignatureVersion(SignVersion.V4);

        // OSSClientBuilder.create() 的链式返回类型是实现类，用 var 避免暴露 SDK 内部类型名
        var builder = OSSClientBuilder.create()
                .endpoint(endpoint)
                .credentialsProvider(CredentialsProviderFactory.newDefaultCredentialProvider(
                        properties.accessKeyId(), properties.accessKeySecret()))
                .clientConfiguration(clientConfiguration);
        String region = properties.region();
        if (region != null && !region.isBlank()) {
            // V4 签名需要地域；显式设置避免从 endpoint 推断失败
            builder = builder.region(region.trim());
        }
        return builder.build();
    }

    /** 拼访问地址：{@code https://{bucket}.{endpointHost}/{key}}（endpoint 的协议与首尾斜杠做归一化）。 */
    private String buildUrl(String key) {
        String endpoint = properties.endpoint().trim();
        String scheme = endpoint.startsWith("http://") ? "http://" : "https://";
        String host = endpoint.replaceFirst("^https?://", "").replaceAll("/+$", "");
        return scheme + properties.bucket() + "." + host + "/" + key;
    }

    /** 容器关闭时释放 OSS 连接池资源。 */
    @PreDestroy
    public void shutdown() {
        OSS current = client;
        if (current != null) {
            client = null;
            current.shutdown();
        }
    }
}