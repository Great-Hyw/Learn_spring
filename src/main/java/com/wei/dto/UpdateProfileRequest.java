package com.wei.dto;

/**
 * 更新资料请求体（契约 3.10.1，部分更新）。
 *
 * <p>两个字段都可为空：null 表示“不修改”；avatar 传空串表示“清空头像”。
 * 不接收 id：当前用户身份一律从 token 解析，忽略前端传入的任何 id。
 * 长度 / 格式 / 大小规则在 UserService 中按业务校验并抛 BizException。
 */
public record UpdateProfileRequest(String nickName, String avatar) {
}