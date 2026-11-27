package com.wei.common;

import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 统一响应包络契约测试：字段名、成功 code/message、data 为 null 时的序列化形态。
 * 前端 axios 拦截器依赖 code/message 两个字段，一旦改名会导致全站报错。
 */
class ResultTest {

    private final JsonMapper mapper = JsonMapper.builder().build();

    @Test
    void successHasCodeZeroAndMessageSuccess() {
        Result result = Result.success();
        assertEquals(0, result.getCode());
        assertEquals("success", result.getMessage());
        assertNull(result.getData());
    }

    @Test
    void successCarriesData() {
        Result result = Result.success("hello");
        assertEquals(0, result.getCode());
        assertEquals("hello", result.getData());
    }

    @Test
    void errorCarriesCodeAndUserFacingMessage() {
        Result result = Result.error(404, "纪念日不存在");
        assertEquals(404, result.getCode());
        assertEquals("纪念日不存在", result.getMessage());
        assertNull(result.getData());
    }

    @Test
    void serializeKeepsContractFieldNames() {
        String json = mapper.writeValueAsString(Result.success());
        assertTrue(json.contains("\"code\":0"), json);
        assertTrue(json.contains("\"message\":\"success\""), json);
        assertTrue(json.contains("\"data\":null"), json);
    }

    @Test
    void pageResultSerializesListAndHasMore() {
        PageResult<String> page = PageResult.of(List.of("a", "b"), true);
        String json = mapper.writeValueAsString(page);
        assertTrue(json.contains("\"list\":[\"a\",\"b\"]"), json);
        assertTrue(json.contains("\"hasMore\":true"), json);
    }

    @Test
    void pageResultNeverReturnsNullList() {
        PageResult<String> page = PageResult.of(null, false);
        assertEquals(List.of(), page.list());
        assertTrue(!page.hasMore());
    }
}