package com.wei.dto;

import lombok.Data;

/**
 * 更新纪念日请求体（docs/接口规范.md 3.4.4，部分更新）。
 *
 * <p>规范要点：
 * <ul>
 *   <li>所有字段均可选：{@code null} 表示请求体未传该字段，Service 必须保持数据库原值；</li>
 *   <li>不能使用 @NotBlank 等必填校验，否则「只传 bgImage 设置背景图」的调用会被误判为非法；</li>
 *   <li>真正传了的字段才在 Service 中做与新建相同的校验；</li>
 *   <li>id / userId / createdAt / updatedAt 不属于请求体，服务端生成/维护，误传同样忽略。</li>
 * </ul>
 */
@Data
public class UpdateAnniversaryRequest {

    /** 名称；传了才更新，trim 后 1–20 字。 */
    private String title;

    /** 日期；传了才更新，严格 YYYY-MM-DD 且不得晚于今天。 */
    private String date;

    /** 类型；传了才更新，仅允许 8 个枚举值之一。 */
    private String type;

    /** emoji 图标；传了才更新。 */
    private String icon;

    /** 主题色；传了才更新，须匹配 ^#[0-9a-fA-F]{6}$。 */
    private String color;

    /** 是否每年重复；传了才更新。 */
    private Boolean isYearly;

    /** 备注；传了才更新（允许显式传 "" 清空），≤120 字。 */
    private String note;

    /** 背景图；传了才更新（允许显式传 "" 清除背景图），不传则保持原背景图不变。 */
    private String bgImage;
}