package com.wei.dto;

/**
 * /welcome 兼容接口的请求体（契约外的历史接口，前端旧版本用来做人机验证）。
 *
 * <p>rtoken 同样用 Object 宽松接收：旧前端可能传字符串，也可能把 Vue ref 对象整体传上来；
 * 是否校验以及校验失败文案由 AuthService 统一处理。请求体允许为空。
 */
public record WelcomeRequest(Object rtoken) {
}