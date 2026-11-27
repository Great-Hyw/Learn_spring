package com.wei.dto;

/**
 * 登录/注册成功后的响应体（data 部分）。
 *
 * <p>按用户要求，token 不再通过响应体返回，而是写入 HttpOnly Cookie（见 {@code TokenCookie}），
 * 因此这里只暴露用户信息；响应结构为 {@code {"user": {...}}}，前端仍然可以
 * {@code data.user} 取到当前登录用户。
 *
 * @param user 已剔除密码的用户信息（null 字段已归一化为空串）
 */
public record LoginData(UserInfo user) {
}