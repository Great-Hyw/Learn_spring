package com.wei.interceptor;

import com.wei.util.JwtUtil;
import com.wei.util.TokenCookie;
import com.wei.util.UserContext;
import io.jsonwebtoken.Claims;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.servlet.HandlerInterceptor;

import java.io.IOException;

/**
 * 登录拦截器：校验 token 并把 userId 写入 {@link UserContext}。
 *
 * <p>token 读取顺序（兼容新旧前端）：
 * <ol>
 *   <li>HttpOnly Cookie（登录/注册成功后由服务端写入，浏览器自动携带）；</li>
 *   <li>{@code Authorization: Bearer <token>} 请求头（旧前端、Postman、自动化脚本仍可用）。</li>
 * </ol>
 *
 * <p>失败时返回统一包络：HTTP 401 + {@code {"code":401,"message":"未登录或登录已过期"}}，
 * 并顺手清除失效 Cookie，避免浏览器反复携带过期 token。
 * （此处直接写固定 JSON，避免依赖具体 JSON 库版本。）
 */
@Slf4j
@Component
public class LoginInterceptor implements HandlerInterceptor {

    private static final String BEARER_PREFIX = "Bearer ";

    /** 401 统一响应体：与 Result.error(401, ...) 的 JSON 结构完全一致。 */
    private static final String UNAUTHORIZED_BODY = "{\"code\":401,\"message\":\"未登录或登录已过期\",\"data\":null}";

    private final JwtUtil jwtUtil;
    private final TokenCookie tokenCookie;

    public LoginInterceptor(JwtUtil jwtUtil, TokenCookie tokenCookie) {
        this.jwtUtil = jwtUtil;
        this.tokenCookie = tokenCookie;
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler)
            throws IOException {
        // CORS 预检请求直接放行，由 Spring MVC 的 CORS 配置响应
        if ("OPTIONS".equalsIgnoreCase(request.getMethod())) {
            return true;
        }

        String token = tokenCookie.read(request);
        if (!StringUtils.hasText(token)) {
            token = readBearerToken(request);
        }
        if (!StringUtils.hasText(token)) {
            return reject(response);
        }

        try {
            Claims claims = jwtUtil.parseToken(token);
            Integer userId = jwtUtil.getUserId(claims);
            if (userId == null) {
                return reject(response);
            }
            UserContext.set(userId);
            return true;
        } catch (RuntimeException e) {
            log.debug("token 校验失败: {}", e.getMessage());
            return reject(response);
        }
    }

    @Override
    public void afterCompletion(HttpServletRequest request, HttpServletResponse response, Object handler,
                                Exception ex) {
        // 线程复用前必须清理，避免用户身份串号
        UserContext.clear();
    }

    /** 读取 Authorization: Bearer 头；不存在或格式不对返回 null。 */
    private String readBearerToken(HttpServletRequest request) {
        String authorization = request.getHeader("Authorization");
        if (authorization == null || !authorization.startsWith(BEARER_PREFIX)) {
            return null;
        }
        return authorization.substring(BEARER_PREFIX.length()).trim();
    }

    private boolean reject(HttpServletResponse response) throws IOException {
        // 清除失效 Cookie：max-age=0，下次请求浏览器不再携带
        tokenCookie.clear(response);
        response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
        response.setCharacterEncoding("UTF-8");
        response.setContentType("application/json;charset=UTF-8");
        response.getWriter().write(UNAUTHORIZED_BODY);
        response.getWriter().flush();
        return false;
    }
}