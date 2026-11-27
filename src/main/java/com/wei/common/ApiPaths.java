package com.wei.common;

/**
 * 接口路径常量。
 *
 * <p>历史原因：接口规范要求后端路径不带 {@code /api}（由网关/代理剥离），
 * 但本仓库当前前端直连 {@code http://localhost:8080/api} 且 Vite 未配置代理，
 * 为同时兼容「直连带 /api」与「网关剥离 /api」两种部署方式，
 * 每个接口同时注册带与不带 {@code /api} 的路径（双映射）。
 * 两种路径行为完全一致，规范中的「后端路径」以不带 /api 的为准。
 */
public final class ApiPaths {

    private ApiPaths() {
    }

    public static final String AUTH_LOGIN = "/auth/login";
    public static final String AUTH_LOGIN_API = "/api/auth/login";
    public static final String AUTH_REGISTER = "/auth/register";
    public static final String AUTH_REGISTER_API = "/api/auth/register";
    public static final String AUTH_PROFILE = "/auth/profile";
    public static final String AUTH_PROFILE_API = "/api/auth/profile";
    public static final String WELCOME = "/welcome";
    public static final String WELCOME_API = "/api/welcome";

    public static final String ANNIVERSARIES = "/anniversaries";
    public static final String ANNIVERSARIES_API = "/api/anniversaries";
    public static final String ANNIVERSARY_BY_ID = "/anniversaries/{id}";
    public static final String ANNIVERSARY_BY_ID_API = "/api/anniversaries/{id}";

    public static final String UPLOAD = "/upload";
    public static final String UPLOAD_API = "/api/upload";
    public static final String PHOTOS = "/photos";
    public static final String PHOTOS_API = "/api/photos";

    public static final String USER_PROFILE = "/user/profile";
    public static final String USER_PROFILE_API = "/api/user/profile";
    public static final String USER_PASSWORD = "/user/password";
    public static final String USER_PASSWORD_API = "/api/user/password";
    public static final String USER_PREFERENCES = "/user/preferences";
    public static final String USER_PREFERENCES_API = "/api/user/preferences";

    public static final String BIRTHDAYS = "/birthdays";
    public static final String BIRTHDAYS_API = "/api/birthdays";
    public static final String BIRTHDAY_BY_ID = "/birthdays/{id}";
    public static final String BIRTHDAY_BY_ID_API = "/api/birthdays/{id}";
}
