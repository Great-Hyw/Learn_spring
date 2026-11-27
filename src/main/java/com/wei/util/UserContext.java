package com.wei.util;

import com.wei.exception.BizException;

/**
 * 当前登录用户上下文（ThreadLocal）。
 *
 * <p>由 {@code LoginInterceptor} 在 token 校验通过后写入，请求结束时清理；
 * Service/Controller 一律通过本类获取 userId，绝不信任前端传入的 user_id/id。
 */
public final class UserContext {

    private static final ThreadLocal<Integer> CURRENT_USER_ID = new ThreadLocal<>();

    private UserContext() {
    }

    public static void set(Integer userId) {
        CURRENT_USER_ID.set(userId);
    }

    public static Integer get() {
        return CURRENT_USER_ID.get();
    }

    /** 获取当前用户 id；理论上拦截器已保证非空，这里做防御性校验。 */
    public static Integer requireUserId() {
        Integer userId = CURRENT_USER_ID.get();
        if (userId == null) {
            throw BizException.unauthorized("未登录或登录已过期");
        }
        return userId;
    }

    public static void clear() {
        CURRENT_USER_ID.remove();
    }
}
