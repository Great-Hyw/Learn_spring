package com.wei.controller;

import com.wei.common.ApiPaths;
import com.wei.common.Result;
import com.wei.dto.CreateAnniversaryRequest;
import com.wei.dto.UpdateAnniversaryRequest;
import com.wei.exception.BizException;
import com.wei.pojo.Anniversaries;
import com.wei.service.AnniversariesService;
import jakarta.validation.Valid;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

/**
 * 纪念日接口（docs/接口规范.md 3.4）。
 *
 * <p>路由约定：不写类级 @RequestMapping，每个方法同时映射「不带 /api」与「带 /api」两条路径
 * （常量见 {@link ApiPaths}）。规范要求后端路径不带 /api（由 Vite 代理剥前缀），
 * 双路径是为了兼容直连调用。全部接口都要求登录：LoginInterceptor 统一校验并由
 * UserContext 提供当前用户，控制器不接收 userId 参数。
 *
 * <p>响应约定：统一返回 {@link Result}（code/message/data），HTTP 状态码与 code 一致：
 * 成功 200（新建 201）、业务异常 4xx、未知异常 500，均由 GlobalExceptionHandler 兜底。
 */
@Slf4j
@RestController
public class AnniversariesController {

    private final AnniversariesService anniversariesService;

    /** 构造器注入（工程约定：final 字段 + 构造器）。 */
    public AnniversariesController(AnniversariesService anniversariesService) {
        this.anniversariesService = anniversariesService;
    }

    /** GET /anniversaries：当前用户全部纪念日，date 升序（同日 id 升序），无数据返回 []。 */
    @GetMapping({ApiPaths.ANNIVERSARIES, ApiPaths.ANNIVERSARIES_API})
    public ResponseEntity<Result> list() {
        return ResponseEntity.ok(Result.success(anniversariesService.list()));
    }

    /** GET /anniversaries/{id}：不存在或不属于当前用户 → 404「纪念日不存在」。 */
    @GetMapping({ApiPaths.ANNIVERSARY_BY_ID, ApiPaths.ANNIVERSARY_BY_ID_API})
    public ResponseEntity<Result> detail(@PathVariable("id") String id) {
        return ResponseEntity.ok(Result.success(anniversariesService.getById(parseId(id))));
    }

    /** POST /anniversaries：新建成功返回 201 + 服务端生成的完整对象。 */
    @PostMapping({ApiPaths.ANNIVERSARIES, ApiPaths.ANNIVERSARIES_API})
    public ResponseEntity<Result> create(@Valid @RequestBody CreateAnniversaryRequest request) {
        Anniversaries created = anniversariesService.create(request);
        // 规范 3.4.3：新建返回 HTTP 201
        return ResponseEntity.status(HttpStatus.CREATED).body(Result.success(created));
    }

    /** PUT /anniversaries/{id}：部分更新，未传字段保持原值，返回最新完整对象。 */
    @PutMapping({ApiPaths.ANNIVERSARY_BY_ID, ApiPaths.ANNIVERSARY_BY_ID_API})
    public ResponseEntity<Result> update(@PathVariable("id") String id,
                                         @Valid @RequestBody UpdateAnniversaryRequest request) {
        return ResponseEntity.ok(Result.success(anniversariesService.update(parseId(id), request)));
    }

    /** DELETE /anniversaries/{id}：成功 200 且 data 为 null；不存在或他人 → 404。 */
    @DeleteMapping({ApiPaths.ANNIVERSARY_BY_ID, ApiPaths.ANNIVERSARY_BY_ID_API})
    public ResponseEntity<Result> delete(@PathVariable("id") String id) {
        anniversariesService.delete(parseId(id));
        // 规范 3.4.5：成功 200，data 为 null；不删除 OSS 图片（图片可能被多个纪念日共用）
        return ResponseEntity.ok(Result.success());
    }

    /**
     * 路径 id 按字符串接收后再转数字。
     *
     * <p>规范允许 {id} 为 number 或 string 原样接收：直接声明 Integer 时，非数字 id 会在参数绑定阶段
     * 抛 MethodArgumentTypeMismatchException（落到全局 500），而语义上「非数字 id 必然不存在」，
     * 应返回 404「纪念日不存在」。因此这里手动转换并统一抛 notFound。
     */
    private Integer parseId(String id) {
        try {
            return Integer.valueOf(id);
        } catch (NumberFormatException e) {
            log.warn("纪念日 id 非数字: {}", id);
            throw BizException.notFound("纪念日不存在");
        }
    }
}