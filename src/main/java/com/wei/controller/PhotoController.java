package com.wei.controller;

import com.wei.common.ApiPaths;
import com.wei.common.Result;
import com.wei.dto.DeletePhotoRequest;
import com.wei.dto.DeletePhotoResponse;
import com.wei.dto.UploadPhotoResponse;
import com.wei.service.PhotoService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

/**
 * 照片接口（规范 docs/接口规范.md 3.5–3.7）。
 *
 * <p>每个方法同时注册裸路径与 {@code /api} 前缀路径（如 {@code /upload} 与 {@code /api/upload}），
 * 满足前端开发代理与直连两种部署形态；映射写在方法级注解上。
 *
 * <p>职责边界：Controller 只做参数接收/HTTP 语义（201/200），
 * 校验与业务规则（400/404/500 文案）都在 Service，userId 由 Service 从 token 取。
 */
@RestController
public class PhotoController {

    private final PhotoService photoService;

    public PhotoController(PhotoService photoService) {
        this.photoService = photoService;
    }

    /**
     * 上传图片（规范 3.5）。
     *
     * <p>multipart 字段名严格为 {@code file}；{@code anniversaryId} 可选（query 或 form 均可），
     * 只做原样回显。缺少文件由 Service 抛 400「缺少上传文件」。
     * 成功返回 <b>201</b> + 响应体（不含 id）。
     */
    @PostMapping({ApiPaths.UPLOAD, ApiPaths.UPLOAD_API})
    public ResponseEntity<Result> upload(
            @RequestPart(value = "file", required = false) MultipartFile file,
            @RequestParam(value = "anniversaryId", required = false) Integer anniversaryId) {
        UploadPhotoResponse data = photoService.upload(file, anniversaryId);
        return ResponseEntity.status(HttpStatus.CREATED).body(Result.success(data));
    }

    /**
     * 图片列表（规范 3.6）：可选 {@code lastId} keyset 游标，固定 20 条/页。
     *
     * <p>200，data 为 {@code {list:[...], hasMore:boolean}}；无数据时 list 为 {@code []}。
     */
    @GetMapping({ApiPaths.PHOTOS, ApiPaths.PHOTOS_API})
    public ResponseEntity<Result> list(
            @RequestParam(value = "lastId", required = false) Integer lastId) {
        return ResponseEntity.ok(Result.success(photoService.list(lastId)));
    }

    /**
     * 删除图片（规范 3.7）：body {@code {"key":"..."}}，key 缺失由 jakarta validation
     * 返回 400「缺少图片 key」；查不到（含他人图片）由 Service 返回 404「图片不存在」。
     *
     * <p>200，data 为 {@code {affectedIds:[...]}}（删除前引用该图的当前用户纪念日 id）。
     */
    @DeleteMapping({ApiPaths.PHOTOS, ApiPaths.PHOTOS_API})
    public ResponseEntity<Result> delete(@Valid @RequestBody DeletePhotoRequest request) {
        DeletePhotoResponse data = photoService.delete(request.getKey());
        return ResponseEntity.ok(Result.success(data));
    }
}