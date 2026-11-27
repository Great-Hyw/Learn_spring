package com.wei.pojo;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 纪念日响应实体（docs/接口规范.md 3.4.A）。
 *
 * <p>规范要点：
 * <ul>
 *   <li>响应只暴露业务字段；<b>绝不出现</b> userId / ikey 等内部字段，归属由 token 判定；</li>
 *   <li>date 使用 {@link LocalDate}（JSON 序列化为 {@code YYYY-MM-DD}）；</li>
 *   <li>createdAt / updatedAt 使用 {@link LocalDateTime}（JSON 序列化为 ISO 8601 时间）；</li>
 *   <li>note / bgImage 无值时必须返回 {@code ""} 而不是 null（由 Service 统一补齐）。</li>
 * </ul>
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class Anniversaries {

    /** 主键，由数据库自增生成。 */
    private Integer id;

    /** 名称，1–20 字（入库前已 trim 并校验）。 */
    private String title;

    /** 纪念日日期，格式严格 YYYY-MM-DD，不得晚于当天。 */
    private LocalDate date;

    /** 类型枚举：love/meet/proposal/birthday/festival/travel/gift/custom。 */
    private String type;

    /** emoji 图标，缺省 "⭐"。 */
    private String icon;

    /** 主题色 #RRGGBB，缺省 "#ff6b9d"。 */
    private String color;

    /** 是否每年重复，缺省 false。 */
    private Boolean isYearly;

    /** 备注，0–120 字，无备注为 ""。 */
    private String note;

    /** 背景图 URL，无自定义背景为 ""。 */
    private String bgImage;

    /** 创建时间，服务端生成。 */
    private LocalDateTime createdAt;

    /** 最后更新时间，服务端生成/刷新。 */
    private LocalDateTime updatedAt;
}