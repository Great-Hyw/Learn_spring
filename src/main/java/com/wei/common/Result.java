package com.wei.common;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 统一响应包络：{@code {code, message, data}}。
 *
 * <p>约定（见 docs/接口规范.md 1.2）：
 * <ul>
 *   <li>成功：code = 0，message = "success"；</li>
 *   <li>失败：code 与 HTTP 状态码保持一致，message 为直接面向用户的中文文案；</li>
 *   <li>前端 axios 拦截器只认 code，非 0 时把 message 以 toast 展示。</li>
 * </ul>
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class Result {

    private int code;
    private String message;
    private Object data;

    /** 成功且无业务数据（data 为 null）。 */
    public static Result success() {
        return new Result(0, "success", null);
    }

    /** 成功并携带业务数据。 */
    public static Result success(Object data) {
        return new Result(0, "success", data);
    }

    /** 失败：code 必须与 HTTP 状态码一致。 */
    public static Result error(int code, String message) {
        return new Result(code, message, null);
    }
}
