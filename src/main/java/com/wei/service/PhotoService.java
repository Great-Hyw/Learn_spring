package com.wei.service;

import com.wei.common.PageResult;
import com.wei.dto.DeletePhotoResponse;
import com.wei.dto.UploadPhotoResponse;
import com.wei.pojo.Photo;
import org.springframework.web.multipart.MultipartFile;

/**
 * 照片服务（规范 docs/接口规范.md 3.5–3.7）。
 *
 * <p>userId 一律由实现从 token（{@code UserContext}）读取，方法签名不接收 userId，
 * 从接口层杜绝“传谁的 id 就操作谁的数据”的风险。
 */
public interface PhotoService {

    /**
     * 上传图片到 OSS 并登记到 {@code user.photo}。
     *
     * @param file          multipart 字段 {@code file}，可能为 null（由实现抛出「缺少上传文件」）
     * @param anniversaryId 可选，前端携带的所属纪念日 id；仅原样回显，不落库、
     *                      也不会自动修改该纪念日的 bg_image（规范 3.5.6 两步流程）
     * @return key/url/name/size/createdAt（不含 id）+ anniversaryId 回显
     */
    UploadPhotoResponse upload(MultipartFile file, Integer anniversaryId);

    /**
     * 当前用户的图片列表，固定每页 20 条，按 id 倒序 keyset 分页。
     *
     * @param lastId 上一页最后一条的 id；首页传 null
     * @return {@code {list, hasMore}}，无数据时 list 为空数组
     */
    PageResult<Photo> list(Integer lastId);

    /**
     * 删除图片：先删 OSS 再在一个事务里删记录并清空引用该图的纪念日 bg_image。
     *
     * @param key 图片对象 key（对应 {@code user.photo._key}）
     * @return 删除前引用了该图的当前用户纪念日 id 列表（无引用时为空数组）
     */
    DeletePhotoResponse delete(String key);
}