package com.wei.dto;

import jakarta.validation.constraints.NotBlank;

/**
 * 修改密码请求体（契约 3.10.2）。
 *
 * <p>旧密码必填；新密码至少 6 位（空白同样视为不足 6 位，文案与规范一致）。
 * 旧密码是否匹配、新密码长度等业务规则在 UserService 中校验。
 */
public record ChangePasswordRequest(

        @NotBlank(message = "原密码错误")
        String oldPassword,

        @NotBlank(message = "新密码至少 6 位")
        String newPassword
) {
}