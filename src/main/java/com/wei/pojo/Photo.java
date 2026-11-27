package com.wei.pojo;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;

/**
 * 相册图片行（对应表 {@code user.photo}）。
 *
 * <p>规范依据（docs/接口规范.md 2.4 / 3.5.4 / 3.6.3）：
 * <ul>
 *   <li>只保留列表行字段 {@code id/key/userId/url/name/size/createdAt}，
 *       {@code lastId} 等请求参数不属于实体，已删除；</li>
 *   <li>{@code id} 只在 {@code GET /photos} 列表中返回（前端 keyset 分页游标），
 *       上传响应由 {@code UploadPhotoResponse} 承载且不含 id；</li>
 *   <li>数据库列 {@code _key} 映射为属性 {@code key}；</li>
 *   <li>{@code createdAt} 为 {@link LocalDate}，序列化为 {@code YYYY-MM-DD}
 *       （规范 3.5.4：上传日期只到天）。</li>
 * </ul>
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class Photo {

    /** 图片记录 id（仅列表接口返回，作为 lastId 游标）。 */
    private Integer id;

    /** 对象存储 key，对应数据库列 {@code _key}，删除接口按它定位。 */
    private String key;

    /** 所属用户 id，一律来自 token，绝不信任前端传入。 */
    private Integer userId;

    /** 可公开访问的图片地址（前端直接用作 CSS 背景图）。 */
    private String url;

    /** 原始文件名。 */
    private String name;

    /** 文件字节数。 */
    private Long size;

    /** 上传日期，JSON 形如 "2026-10-11"。 */
    @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = "yyyy-MM-dd")
    private LocalDate createdAt;
}