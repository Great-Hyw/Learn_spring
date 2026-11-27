package com.wei.exception;

/**
 * 业务异常：由 Service/Controller 主动抛出，携带与 HTTP 状态码一致的 code。
 *
 * <p>只能表达客户端可预期的失败（400 参数/业务冲突、401 未登录、404 不存在或无权）。
 * 未预期异常一律交给全局兜底处理为 500，message 固定「服务器内部错误」，绝不暴露堆栈。
 */
public class BizException extends RuntimeException {

    private final int code;

    private BizException(int code, String message) {
        super(message);
        this.code = code;
    }

    public int getCode() {
        return code;
    }

    public static BizException badRequest(String message) {
        return new BizException(400, message);
    }

    public static BizException unauthorized(String message) {
        return new BizException(401, message);
    }

    public static BizException notFound(String message) {
        return new BizException(404, message);
    }
}
