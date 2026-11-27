package com.wei.pojo;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonIgnore;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 生日实体，对应表 {@code user.birthdays}（见 docs/接口规范.md 2.6 / 3.9.2）。
 *
 * <p>与接口约定相关的要点：
 * <ul>
 *   <li>{@code userId} 只从 token 解析，禁止出现在响应中，故加 {@link JsonIgnore}；</li>
 *   <li>{@code birthday} 前端只传年月日，响应统一序列化为 {@code YYYY-MM-DD}；
 *       库中为 DATETIME，写入时按当天 {@code 00:00:00} 存储（不计时刻）；</li>
 *   <li>{@code createdAt / updatedAt} 序列化为 {@code yyyy-MM-dd'T'HH:mm:ss}，与规范示例一致。</li>
 * </ul>
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class Birthday {

    /** 主键，自增。 */
    private Integer id;

    /** 归属用户 id：只从 token 取，永不返回给前端。 */
    @JsonIgnore
    private Integer userId;

    /** 生日（只有年月日）；序列化为 "YYYY-MM-DD"，库里存当天 0 点。 */
    @JsonFormat(pattern = "yyyy-MM-dd")
    @DateTimeFormat(pattern = "yyyy-MM-dd")
    private LocalDate birthday;

    /** 创建时间。 */
    @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss")
    private LocalDateTime createdAt;

    /** 最后更新时间：新增时等于 createdAt，更新时刷新。 */
    @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss")
    private LocalDateTime updatedAt;
}