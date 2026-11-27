package com.wei.dto;

import com.fasterxml.jackson.annotation.JsonAlias;
import jakarta.validation.constraints.NotBlank;

/**
 * 注册请求体。
 *
 * <p>契约 3.2：username 只能是邮箱或纯数字、password ≥6、nickname 可选且缺省取 username。
 * 字段名兼容 userName / username（前端实际发送 userName）。
 *
 * <p>rtoken 声明为 Object 而不是 String：前端注册时把 Vue 的 ref 对象整体塞进了 rtoken
 * （JSON 形如 {@code {"_value":"xxx","__v_isRef":true}}），若声明为 String 会让 Jackson
 * 直接反序列化失败并 400。这里宽松接收，由 Service 提取真实字符串后再校验 Turnstile；
 * 默认关闭 Turnstile 时该字段完全不参与业务。
 */
public record RegisterRequest(

        @JsonAlias({"username", "user_name"})
        @NotBlank(message = "请输入账号和密码")
        String userName,

        @NotBlank(message = "请输入账号和密码")
        String password,

        @JsonAlias({"nickname", "nick_name"})
        String nickName,

        Object rtoken
) {
}