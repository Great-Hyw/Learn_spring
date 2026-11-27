package com.wei.common;

import java.util.List;

/**
 * 游标分页结果：{@code {list, hasMore}}，用于 GET /photos。
 *
 * @param list    当前页数据（无数据时为空数组，绝不返回 null）
 * @param hasMore 是否还有更早的一页
 */
public record PageResult<T>(List<T> list, boolean hasMore) {

    public static <T> PageResult<T> of(List<T> list, boolean hasMore) {
        return new PageResult<>(list == null ? List.of() : list, hasMore);
    }
}
