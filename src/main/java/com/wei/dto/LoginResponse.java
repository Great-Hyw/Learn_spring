package com.wei.dto;

/**
 * 登录 / 注册成功后的服务层返回值（内部结构，不直接序列化给前端）。
 *
 * <p>token 由 Controller 写入 HttpOnly Cookie（{@code TokenCookie}），响应体只返回
 * {@link LoginData}；因此这里的 token 不会出现在 JSON 里，避免凭证暴露给前端 JS。
 * 保证 token 非空、user.id 非空（注册时主键已回填，见 UserMapper.insertUser 的 useGeneratedKeys）。
 */
public record LoginResponse(String token, UserInfo user) {
}