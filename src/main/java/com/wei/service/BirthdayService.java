package com.wei.service;

import com.wei.dto.BirthdayRequest;
import com.wei.pojo.Birthday;

import java.util.List;

/**
 * 生日业务接口（见 docs/接口规范.md 3.9）。
 *
 * <p>用户身份一律由实现类从 {@code UserContext}（token）获取，接口方法不接收 userId，
 * 避免上层误把前端传入的 id 当作用户身份。年龄由前端计算，本模块不做 age 接口。
 */
public interface BirthdayService {

    /**
     * 保存生日：{@code request.id} 为空新增，非空更新（必须属于当前用户）。
     *
     * @param request 保存请求体（id 可空 + 生日字符串）
     * @return 保存后的完整记录（含 id、createdAt、updatedAt，不含 userId）
     */
    Birthday saveOrUpdate(BirthdayRequest request);

    /**
     * 当前用户的生日列表，按 birthday 升序（同日按 id 升序）。
     *
     * @return 列表；无数据时为空列表
     */
    List<Birthday> list();

    /**
     * 删除当前用户的某条生日；不存在或属于他人时抛 404「生日不存在」。
     *
     * @param id 生日主键
     */
    void delete(Integer id);
}