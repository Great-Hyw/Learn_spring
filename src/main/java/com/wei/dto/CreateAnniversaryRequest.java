package com.wei.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

/**
 * 新建纪念日请求体（docs/接口规范.md 3.4.3）。
 *
 * <p>设计说明：
 * <ul>
 *   <li>date 故意用 String 接收：格式/真实日历日期/不得晚于今天等规则在 Service 用严格
 *       {@code DateTimeFormatter} 解析，才能给出规范要求的中文提示（Jackson 直接绑 LocalDate
 *       会先抛反序列化异常，只能得到笼统的「请求参数格式错误」）；</li>
 *   <li>title/type 的存在性与基础格式交给 jakarta validation（中文 message），
 *       trim 后长度、枚举、颜色、备注长度等业务规则在 Service 校验；</li>
 *   <li>id / userId / createdAt / updatedAt 一律由服务端生成，本 DTO 不提供这些字段，
 *       请求体误传也会被 Jackson 忽略；bgImage 新建固定为空串，接收但不使用。</li>
 * </ul>
 */
@Data
public class CreateAnniversaryRequest {

    /** 名称，必填，trim 后 1–20 字。 */
    @NotBlank(message = "标题不能为空")
    private String title;

    /** 日期，必填，严格 YYYY-MM-DD，且不得晚于今天。 */
    @NotBlank(message = "日期格式不正确，应为 YYYY-MM-DD")
    private String date;

    /** 类型，必填，仅允许 8 个枚举值之一。 */
    @NotBlank(message = "类型不合法")
    private String type;

    /** emoji 图标，缺省 "⭐"。 */
    private String icon;

    /** 主题色 #RRGGBB，缺省 "#ff6b9d"。 */
    private String color;

    /** 是否每年重复，缺省 false。 */
    private Boolean isYearly;

    /** 备注，缺省 ""，≤120 字。 */
    private String note;

    /** 新建时不设置背景图（固定 ""），此字段仅为兼容请求体显式传值，服务端忽略。 */
    private String bgImage;
}