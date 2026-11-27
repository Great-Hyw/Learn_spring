package com.wei.exception;

import com.wei.common.Result;
import jakarta.validation.ConstraintViolationException;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.MDC;
import org.springframework.context.support.DefaultMessageSourceResolvable;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.validation.BindException;
import org.springframework.validation.BindingResult;
import org.springframework.validation.FieldError;
import org.springframework.web.HttpMediaTypeNotAcceptableException;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.multipart.support.MissingServletRequestPartException;
import org.springframework.web.servlet.NoHandlerFoundException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

/**
 * 全局异常处理：把异常翻译成「HTTP 状态码与 code 一致」的统一响应包络。
 *
 * <p>分层规则（见 docs/接口规范.md 第五章）：
 * <ul>
 *   <li>参数校验失败 / 请求体格式错误 → 400 + 具体中文提示；</li>
 *   <li>业务异常 {@link BizException} → 按其 code（400/401/404）返回；</li>
 *   <li>资源不存在（静态资源/无 handler） → 404 +「接口不存在」；</li>
 *   <li>方法不支持 → 405；</li>
 *   <li>其它未捕获异常 → 500 + 固定「服务器内部错误」，只记录日志（含堆栈与 traceId），绝不返回堆栈。</li>
 * </ul>
 */
@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler {

    /** 业务异常：已是面向用户的提示，直接按 code 返回。 */
    @ExceptionHandler(BizException.class)
    public ResponseEntity<Result> handleBizException(BizException e) {
        log.warn("业务异常 code={} message={}", e.getCode(), e.getMessage());
        return ResponseEntity.status(e.getCode()).body(Result.error(e.getCode(), e.getMessage()));
    }

    /**
     * @Valid 请求体校验失败。
     * MethodArgumentNotValidException 继承自 BindException，这里统一处理。
     */
    @ExceptionHandler(BindException.class)
    public ResponseEntity<Result> handleBindException(BindException e) {
        String message = firstErrorMessage(e.getBindingResult());
        log.warn("参数校验失败: {}", message);
        return ResponseEntity.badRequest().body(Result.error(400, message));
    }

    /** @Validated 方法参数校验失败（如路径变量、查询参数）。 */
    @ExceptionHandler(ConstraintViolationException.class)
    public ResponseEntity<Result> handleConstraintViolation(ConstraintViolationException e) {
        String message = e.getConstraintViolations().stream()
                .findFirst()
                .map(v -> v.getMessage())
                .orElse("参数不合法");
        log.warn("参数校验失败: {}", message);
        return ResponseEntity.badRequest().body(Result.error(400, message));
    }

    /**
     * 路径变量 / 查询参数类型转换失败（如 /birthdays/abc、/photos?lastId=xyz）。
     * 原实现会落到兜底 500，违反「客户端参数错误必须 400」的规范。
     */
    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<Result> handleTypeMismatch(MethodArgumentTypeMismatchException e) {
        log.warn("请求参数类型不匹配: name={} value={}", e.getName(), e.getValue());
        return ResponseEntity.badRequest().body(Result.error(400, "请求参数格式错误"));
    }

    /** 方法参数级约束校验失败（@Validated + 约束注解在参数上时的统一入口）。 */
    @ExceptionHandler(HandlerMethodValidationException.class)
    public ResponseEntity<Result> handleMethodValidation(HandlerMethodValidationException e) {
        String message = e.getAllErrors().stream()
                .findFirst()
                .map(error -> error.getDefaultMessage())
                .orElse("参数不合法");
        log.warn("方法参数校验失败: {}", message);
        return ResponseEntity.badRequest().body(Result.error(400, message));
    }

    /** 不支持的 Content-Type（如把 JSON 接口当 multipart 调用）。 */
    @ExceptionHandler(HttpMediaTypeNotSupportedException.class)
    public ResponseEntity<Result> handleMediaTypeNotSupported(HttpMediaTypeNotSupportedException e) {
        log.warn("不支持的请求 Content-Type: {}", e.getContentType());
        return ResponseEntity.status(HttpStatus.UNSUPPORTED_MEDIA_TYPE)
                .body(Result.error(415, "不支持的请求内容类型"));
    }

    /** 无法产出客户端可接受的响应类型（Accept 不匹配）。 */
    @ExceptionHandler(HttpMediaTypeNotAcceptableException.class)
    public ResponseEntity<Result> handleMediaTypeNotAcceptable(HttpMediaTypeNotAcceptableException e) {
        log.warn("无法生成客户端可接受的响应类型: {}", e.getMessage());
        return ResponseEntity.status(HttpStatus.NOT_ACCEPTABLE)
                .body(Result.error(406, "不支持的响应类型"));
    }

    /** 请求体不是合法 JSON / 类型转换失败。 */
    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<Result> handleNotReadable(HttpMessageNotReadableException e) {
        log.warn("请求体解析失败: {}", e.getMostSpecificCause().getMessage());
        return ResponseEntity.badRequest().body(Result.error(400, "请求参数格式错误"));
    }

    /** 缺少 multipart 文件字段。 */
    @ExceptionHandler(MissingServletRequestPartException.class)
    public ResponseEntity<Result> handleMissingPart(MissingServletRequestPartException e) {
        log.warn("缺少上传文件字段: {}", e.getRequestPartName());
        return ResponseEntity.badRequest().body(Result.error(400, "缺少上传文件"));
    }

    /** 缺少必填查询参数/表单字段。 */
    @ExceptionHandler(MissingServletRequestParameterException.class)
    public ResponseEntity<Result> handleMissingParameter(MissingServletRequestParameterException e) {
        log.warn("缺少请求参数: {}", e.getParameterName());
        return ResponseEntity.badRequest().body(Result.error(400, "缺少必要参数：" + e.getParameterName()));
    }

    /** 上传文件超过 Spring multipart 上限（业务上限 8MB 由 Service 校验）。 */
    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public ResponseEntity<Result> handleMaxUploadSize(MaxUploadSizeExceededException e) {
        log.warn("上传文件超过大小限制: {}", e.getMessage());
        return ResponseEntity.badRequest().body(Result.error(400, "图片不能超过 8MB"));
    }

    /** HTTP 方法不支持。 */
    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    public ResponseEntity<Result> handleMethodNotSupported(HttpRequestMethodNotSupportedException e) {
        log.warn("请求方法不支持: {}", e.getMethod());
        return ResponseEntity.status(HttpStatus.METHOD_NOT_ALLOWED)
                .body(Result.error(405, "请求方法不支持"));
    }

    /** 接口/静态资源不存在。 */
    @ExceptionHandler({NoResourceFoundException.class, NoHandlerFoundException.class})
    public ResponseEntity<Result> handleNotFound(Exception e) {
        log.warn("接口不存在: {}", e.getMessage());
        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Result.error(404, "接口不存在"));
    }

    /** 兜底：未预期异常一律 500，message 固定，不暴露内部信息。 */
    @ExceptionHandler(Exception.class)
    public ResponseEntity<Result> handleException(Exception e) {
        log.error("未捕获异常 traceId={}", MDC.get("traceId"), e);
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(Result.error(500, "服务器内部错误"));
    }

    private String firstErrorMessage(BindingResult bindingResult) {
        FieldError fieldError = bindingResult.getFieldError();
        if (fieldError != null && fieldError.getDefaultMessage() != null) {
            return fieldError.getDefaultMessage();
        }
        return bindingResult.getGlobalErrors().stream()
                .findFirst()
                .map(DefaultMessageSourceResolvable::getDefaultMessage)
                .orElse("参数不合法");
    }
}
