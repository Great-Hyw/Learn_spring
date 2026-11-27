package com.wei.util;

import com.wei.config.TurnstileProperties;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestTemplate;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.content;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServerError;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

/**
 * Turnstile 客户端行为测试。
 *
 * <p>核心契约（前端登录/注册都会携带 rtoken）：
 * <ul>
 *   <li>未启用：不校验，任何请求都放行（默认配置，兼容旧客户端与本地联调）；</li>
 *   <li>已启用：缺少 rtoken 直接判失败，不能静默跳过；</li>
 *   <li>已启用：只有 siteverify 返回 success=true 才放行；第三方 5xx/超时按失败处理，不抛 500。</li>
 * </ul>
 */
class TurnstileClientTest {

    private static final String VERIFY_URL = "https://challenges.cloudflare.com/turnstile/v0/siteverify";

    @Test
    void disabledTurnstileAlwaysPasses() {
        TurnstileClient client = new TurnstileClient(
                new TurnstileProperties(false, null, null), new RestTemplate());

        assertTrue(client.verify(null));
        assertTrue(client.verify(""));
        assertTrue(client.verify("anything"));
    }

    @Test
    void enabledTurnstileRejectsMissingTokenWithoutCallingRemote() {
        TurnstileClient client = new TurnstileClient(
                new TurnstileProperties(true, "secret", VERIFY_URL), new RestTemplate());

        assertFalse(client.verify(null));
        assertFalse(client.verify("  "));
    }

    @Test
    void enabledTurnstilePassesOnlyWhenCloudflareSaysSuccess() {
        RestTemplate restTemplate = new RestTemplate();
        MockRestServiceServer server = MockRestServiceServer.bindTo(restTemplate).build();
        TurnstileClient client = new TurnstileClient(
                new TurnstileProperties(true, "secret", VERIFY_URL), restTemplate);

        server.expect(requestTo(VERIFY_URL))
                .andExpect(method(HttpMethod.POST))
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_FORM_URLENCODED))
                .andRespond(withSuccess("{\"success\":true}", MediaType.APPLICATION_JSON));
        assertTrue(client.verify("valid-token"));
        server.verify();

        server.reset();
        server.expect(requestTo(VERIFY_URL))
                .andRespond(withSuccess("{\"success\":false,\"error-codes\":[\"invalid-input-response\"]}",
                        MediaType.APPLICATION_JSON));
        assertFalse(client.verify("invalid-token"));
        server.verify();

        server.reset();
        server.expect(requestTo(VERIFY_URL))
                .andRespond(withServerError().body("boom").contentType(MediaType.TEXT_PLAIN));
        // 第三方故障降级为验证失败（由 Service 转 400），绝不能冒泡成 500
        assertFalse(client.verify("whatever"));
    }

    @Test
    void enabledButSecretMissingIsFailure() {
        TurnstileClient client = new TurnstileClient(
                new TurnstileProperties(true, "", VERIFY_URL), new RestTemplate());
        assertFalse(client.verify("token"));
    }

    @Test
    void enabledButVerifyUrlMissingIsFailure() {
        TurnstileClient client = new TurnstileClient(
                new TurnstileProperties(true, "secret", ""), new RestTemplate());
        assertFalse(client.verify("token"));
    }
}