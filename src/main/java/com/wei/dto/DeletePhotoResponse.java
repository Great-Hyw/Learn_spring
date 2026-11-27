package com.wei.dto;

import java.util.List;

/**
 * {@code DELETE /photos} 成功响应 data（规范 3.7.3）。
 *
 * @param affectedIds 删除前以该图（url）作为 bgImage 的<b>当前用户</b>纪念日 id 列表；
 *                    无引用时为空数组 {@code []}，绝不是 null（前端据此提示
 *                    「N 个纪念日背景图已被清空」）
 */
public record DeletePhotoResponse(List<Integer> affectedIds) {

    /** 兜底：即使调用方传入 null 也保证序列化为 {@code []}。 */
    public DeletePhotoResponse {
        affectedIds = affectedIds == null ? List.of() : List.copyOf(affectedIds);
    }
}