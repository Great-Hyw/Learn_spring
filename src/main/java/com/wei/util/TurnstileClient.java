package com.wei.util;

import com.wei.config.TurnstileProperties;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.util.StringUtils;
import org.springframework.web.client.RestTemplate;

import java.util.Map;

/**
 * Cloudflare Turnstile 人机验证客户端（契约 3.2 / 3.4）。
 *
 * <p>设计原则：
 * <ul>
 *   <li>默认关闭：配置未启用时直接放行，不能让第三方不可用阻断登录/注册；</li>
 *   <li>一旦启用则必须带 rtoken：登录与注册都会携带，缺失说明客户端异常，按验证失败返回 400；</li>
 *   <li>只做"是否通过"的判定，不在本类抛业务异常；</li>
 *   <li>网络超时、返回体异常等一律 log.warn 后返回 false，最终由 Service 转成 400
 *       「人机验证失败，请重试」，绝不让第三方故障变成 500（契约要求业务失败有明确 4xx）。</li>
 * </ul>
 */
@Slf4j
@Component
public class TurnstileClient {

    private static final String RESPONSE_FIELD = "response";

    private final TurnstileProperties properties;
    private final RestTemplate restTemplate;

    public TurnstileClient(TurnstileProperties properties, RestTemplate restTemplate) {
        this.properties = properties;
        this.restTemplate = restTemplate;
    }

    /**
     * 校验前端提交的 Turnstile token。
     *
     * @param rtoken 前端字段 rtoken，可能为空
     * @return true 表示放行；false 表示人机验证失败（调用方转 400）
     */
    public boolean verify(String rtoken) {
        // 未启用：直接放行（默认关闭时前端也可能没有 token 可带）
        if (!properties.enabled()) {
            return true;
        }
        // 已启用：登录/注册前端都会携带 rtoken，缺失视为验证失败，不能静默跳过
        if (!StringUtils.hasText(rtoken)) {
            log.warn("Turnstile 已启用但请求未携带 rtoken，按验证失败处理");
            return false;
        }
        if (!StringUtils.hasText(properties.verifyUrl()) || !StringUtils.hasText(properties.secretKey())) {
            log.warn("Turnstile 已启用但 verify-url / secret-key 未配置，按验证失败处理");
            return false;
        }

        try {
            // Cloudflare siteverify 只接受 form 参数 secret + response
            MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
            form.add("secret", properties.secretKey());
            form.add(RESPONSE_FIELD, rtoken);

            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_FORM_URLENCODED);

            ResponseEntity<Map<String, Object>> response = restTemplate.exchange(
                    properties.verifyUrl(),
                    HttpMethod.POST,
                    new HttpEntity<>(form, headers),
                    new ParameterizedTypeReference<Map<String, Object>>() {
                    });

            Map<String, Object> body = response.getBody();
            Object success = body == null ? null : body.get("success");
            boolean passed = Boolean.TRUE.equals(success);
            if (!passed) {
                // 记录 error-codes 便于排障，但不把细节返回给前端
                log.warn("Turnstile 校验未通过，error-codes={}", body == null ? null : body.get("error-codes"));
            }
            return passed;
        } catch (Exception e) {
            // 网络超时（RestTemplate 已配 3s/5s）、DNS、解析异常等：降级为验证失败，绝不抛 500
            log.warn("调用 Turnstile siteverify 异常，按验证失败处理: {}", e.getMessage());
            return false;
        }
    }
}