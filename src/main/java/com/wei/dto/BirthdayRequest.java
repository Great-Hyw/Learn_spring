package com.wei.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

/**
 * 保存生日请求体（见 docs/接口规范.md 3.9.3）：{@code {"id"?: 1, "birthday": "1998-05-20"}}。
 *
 * <p>为什么 {@code birthday} 用 String 接收：规范要求"格式非法 / 晚于今天"统一返回
 * 400「生日不合法」，若直接用 LocalDate 接收，格式错误会被 Jackson 提前转成
 * 泛化的"请求参数格式错误"，无法给出规范文案；用 String 接收后在 Service 里按
 * {@code DateTimeFormatter.ISO_LOCAL_DATE + ResolverStyle.STRICT} 严格解析，
 * 既能拒绝 2026-02-30 这类"看似合法"的日期，又能统一错误提示。
 */
@Data
public class BirthdayRequest {

    /** 可空：为空表示新增；非空表示更新该条生日（必须属于当前用户，否则 404）。 */
    private Integer id;

    /** 生日字符串，严格格式 {@code YYYY-MM-DD}；缺失 / 空白同样返回「生日不合法」。 */
    @NotBlank(message = "生日不合法")
    private String birthday;
}