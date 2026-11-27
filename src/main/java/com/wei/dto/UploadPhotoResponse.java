package com.wei.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonInclude;

import java.time.LocalDate;

/**
 * {@code POST /upload} 成功响应 data（规范 3.5.4）。
 *
 * <p>刻意<b>不含 id</b>：图片记录 id 只由 {@code GET /photos} 列表返回，
 * 前端分页游标只依赖列表接口；上传响应里出现 id 会诱导前端用错游标。
 *
 * <p>{@code anniversaryId} 为可选回显字段：前端上传时可能带上所属纪念日 id，
 * 仅用于原样回传；表 {@code user.photo} 没有 anniversary_id 列，后端<b>不持久化</b>该值，
 * 也绝不在上传时自动修改任何纪念日的 bg_image（规范 3.5.6 两步流程）。
 *
 * @param key           OSS 对象 key，删除时使用
 * @param userId        所属用户 id（从 token 解析，规范 3.5.4 字段表标记为必有）
 * @param url           可访问地址，前端会写入纪念日 bgImage
 * @param name          原始文件名
 * @param size          字节数
 * @param createdAt     上传日期，JSON 形如 "2026-10-11"
 * @param anniversaryId 前端请求携带的纪念日 id，未携带时不输出该字段
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record UploadPhotoResponse(
        String key,
        Integer userId,
        String url,
        String name,
        Long size,
        @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = "yyyy-MM-dd") LocalDate createdAt,
        Integer anniversaryId) {
}