package com.wei.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

/**
 * {@code DELETE /photos} 请求体（规范 3.7.2）。
 *
 * <p>字段名严格为 {@code key}（无下划线），值对应 {@code user.photo._key} 列；
 * key 通过请求体传输而不是拼进 URL，避免 key 含 {@code /} 时路由解析出错。
 */
@Data
public class DeletePhotoRequest {

    /** OSS 对象 key；缺失或空白时由全局异常处理返回 400「缺少图片 key」。 */
    @NotBlank(message = "缺少图片 key")
    private String key;
}