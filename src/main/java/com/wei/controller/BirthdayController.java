package com.wei.controller;

import com.wei.common.ApiPaths;
import com.wei.common.Result;
import com.wei.dto.BirthdayRequest;
import com.wei.pojo.Birthday;
import com.wei.service.BirthdayService;
import jakarta.validation.Valid;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 生日接口（见 docs/接口规范.md 3.9）：保存、列表、删除共 3 个接口，均需登录。
 *
 * <p>路径约定：类上不加 @RequestMapping，方法级同时注册「不带 /api」与「带 /api」
 * 两条路径（常量见 {@link ApiPaths}），兼容网关剥离 /api 与前端直连两种部署方式。
 *
 * <p>状态码与响应体由全局异常处理器统一处理：成功 200 + code=0；
 * 业务失败由 Service 抛 {@code BizException}，HTTP 状态码与 code 保持一致。
 * 本模块不实现 {@code GET /birthdays/{id}/age}：年龄由前端本地计算（规范 3.9.1）。
 */
@Slf4j
@RestController
public class BirthdayController {

    private final BirthdayService birthdayService;

    public BirthdayController(BirthdayService birthdayService) {
        this.birthdayService = birthdayService;
    }

    /**
     * 保存生日：id 为空新增，非空更新（规范 3.9.3）。
     *
     * @param request 请求体 {@code {"id"?: 1, "birthday": "1998-05-20"}}
     * @return 200 + 保存后的完整记录（不含 userId）
     */
    @PostMapping({ApiPaths.BIRTHDAYS, ApiPaths.BIRTHDAYS_API})
    public ResponseEntity<Result> save(@Valid @RequestBody BirthdayRequest request) {
        Birthday saved = birthdayService.saveOrUpdate(request);
        return ResponseEntity.ok(Result.success(saved));
    }

    /**
     * 当前用户的生日列表，按 birthday 升序（规范 3.9.4）；无数据返回空数组。
     *
     * @return 200 + 生日数组
     */
    @GetMapping({ApiPaths.BIRTHDAYS, ApiPaths.BIRTHDAYS_API})
    public ResponseEntity<Result> list() {
        List<Birthday> birthdays = birthdayService.list();
        return ResponseEntity.ok(Result.success(birthdays));
    }

    /**
     * 删除生日：只能删自己的，不存在或属于他人返回 404（规范 3.9.5）。
     *
     * @param id 生日主键
     * @return 200 + data 为 null
     */
    @DeleteMapping({ApiPaths.BIRTHDAY_BY_ID, ApiPaths.BIRTHDAY_BY_ID_API})
    public ResponseEntity<Result> delete(@PathVariable("id") Integer id) {
        birthdayService.delete(id);
        return ResponseEntity.ok(Result.success());
    }
}