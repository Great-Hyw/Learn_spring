package com.wei.service;

import com.wei.common.PageResult;
import com.wei.config.OssProperties;
import com.wei.dto.DeletePhotoResponse;
import com.wei.dto.UploadPhotoResponse;
import com.wei.exception.BizException;
import com.wei.mapper.PhotoMapper;
import com.wei.pojo.Photo;
import com.wei.util.ImageTypeDetector;
import com.wei.util.OssUtil;
import com.wei.util.UserContext;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * 照片服务实现（规范 docs/接口规范.md 3.5 / 3.6 / 3.7）。
 *
 * <p>关键约定：
 * <ul>
 *   <li>userId 只从 token（{@link UserContext}）取，任何接口参数都不可信；</li>
 *   <li>校验顺序与文案严格按规范：file 空 → 400「缺少上传文件」；超过 8MB →
 *       400「图片不能超过 8MB」；Content-Type 白名单不通过或魔数与声明不符 →
 *       400「仅支持图片文件」；删除查不到（含他人图片）→ 404「图片不存在」；</li>
 *   <li>OSS 未配置或上传/删除失败时<b>不</b>转成 4xx，而是让异常冒泡，
 *       由全局异常处理统一返回 500「服务器内部错误」（规范 3.5.7 / 2.4 错误码约定）；</li>
 *   <li>上传绝不自动修改纪念日 bg_image：上传与设置背景图是两步（规范 3.5.6）。</li>
 * </ul>
 */
@Slf4j
@Service
public class PhotoImpl implements PhotoService {

    /** 允许的 Content-Type 白名单（规范 3.5.2），与魔数嗅探结果必须一致。 */
    private static final Set<String> ALLOWED_CONTENT_TYPES =
            Set.of("image/jpeg", "image/png", "image/webp", "image/gif");

    /** 每页固定 20 条（规范 3.6.4）。 */
    private static final int PAGE_SIZE = 20;

    /** 配置缺失时的兜底上限：8MB（规范 3.5.3）。 */
    private static final long DEFAULT_MAX_IMAGE_SIZE = 8L * 1024 * 1024;

    private static final String MSG_FILE_REQUIRED = "缺少上传文件";
    private static final String MSG_FILE_TOO_LARGE = "图片不能超过 8MB";
    private static final String MSG_UNSUPPORTED_TYPE = "仅支持图片文件";
    private static final String MSG_PHOTO_NOT_FOUND = "图片不存在";
    private static final String MSG_KEY_REQUIRED = "缺少图片 key";

    private final PhotoMapper photoMapper;
    private final OssUtil ossUtil;
    private final OssProperties ossProperties;

    public PhotoImpl(PhotoMapper photoMapper, OssUtil ossUtil, OssProperties ossProperties) {
        this.photoMapper = photoMapper;
        this.ossUtil = ossUtil;
        this.ossProperties = ossProperties;
    }

    /**
     * 上传图片：校验 → 上传 OSS → 写入 user.photo。
     *
     * <p>不做 @Transactional：这里只有一条 insert，若插入失败则补偿删除刚上传的
     * OSS 对象（避免产生无数据库记录引用的孤儿文件），无需跨库事务。
     */
    @Override
    public UploadPhotoResponse upload(MultipartFile file, Integer anniversaryId) {
        Integer userId = UserContext.requireUserId(); // 无 token 时上层已 401；这里再兜一层

        ImageTypeDetector.ImageType imageType = validateAndDetect(file);

        OssUtil.UploadedObject uploaded =
                ossUtil.upload(file, userId, imageType.extension(), imageType.mimeType());

        Photo photo = new Photo();
        photo.setKey(uploaded.key());
        photo.setUserId(userId);
        photo.setUrl(uploaded.url());
        photo.setName(resolveOriginalName(file));
        photo.setSize(file.getSize());
        photo.setCreatedAt(LocalDate.now());
        try {
            photoMapper.insert(photo);
        } catch (RuntimeException insertError) {
            // 数据库写入失败：尽最大努力清理刚上传的对象，原始异常继续向上抛（→ 500）
            try {
                ossUtil.delete(uploaded.key());
            } catch (RuntimeException cleanupError) {
                log.warn("上传补偿删除 OSS 对象失败 userId={} key={}", userId, uploaded.key(), cleanupError);
                insertError.addSuppressed(cleanupError);
            }
            throw insertError;
        }

        log.info("照片上传成功 userId={} key={} size={} type={}",
                userId, uploaded.key(), photo.getSize(), imageType.mimeType());
        // anniversaryId 仅原样回显：photo 表没有该列，不持久化；也绝不动纪念日 bg_image
        return new UploadPhotoResponse(uploaded.key(), userId, uploaded.url(),
                photo.getName(), photo.getSize(), photo.getCreatedAt(), anniversaryId);
    }

    /**
     * 图片列表：固定 20 条/页，按 id 倒序 keyset 分页。
     *
     * <p>实现按规范 3.6.4 多查 1 条（LIMIT 21）：能查到 21 条即 hasMore=true，
     * 再截断为 20 条返回；空结果返回空数组（不是 null、不是提示字符串）。
     */
    @Override
    public PageResult<Photo> list(Integer lastId) {
        Integer userId = UserContext.requireUserId();
        int queryLimit = PAGE_SIZE + 1;

        List<Photo> rows = (lastId == null)
                ? photoMapper.findPage(userId, queryLimit)
                : photoMapper.findPageBefore(userId, lastId, queryLimit);

        if (rows == null || rows.isEmpty()) {
            return PageResult.of(List.of(), false);
        }
        boolean hasMore = rows.size() > PAGE_SIZE;
        List<Photo> page = hasMore ? List.copyOf(rows.subList(0, PAGE_SIZE)) : rows;
        return PageResult.of(page, hasMore);
    }

    /**
     * 删除图片（规范 3.7.3，采用推荐方案 B）。
     *
     * <p>执行顺序：
     * <ol>
     *   <li>按 key + user_id 查记录，查不到（含他人图片）→ 404「图片不存在」；</li>
     *   <li>在删除<b>前</b>查出以该图 url 为 bg_image 的当前用户纪念日 id；</li>
     *   <li>先删 OSS：失败则抛异常，事务回滚，数据库保持原样（规范要求“OSS 失败不改库”）；</li>
     *   <li>同一事务里删除 photo 行，并把这些纪念日的 bg_image 置为 ''；</li>
     *   <li>返回删除前查到的 affectedIds（无引用时为空数组）。</li>
     * </ol>
     *
     * <p>OSS 删除不存在的对象在服务端视为成功（幂等），因此无需特殊判断。
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public DeletePhotoResponse delete(String key) {
        Integer userId = UserContext.requireUserId();
        String requestedKey = (key == null) ? "" : key.trim();
        if (requestedKey.isEmpty()) {
            throw BizException.badRequest(MSG_KEY_REQUIRED);
        }

        Photo photo = photoMapper.findByKeyAndUser(requestedKey, userId);
        if (photo == null) {
            // 统一文案，不区分“不存在”和“他人图片”，避免被枚举探测
            throw BizException.notFound(MSG_PHOTO_NOT_FOUND);
        }

        // 删除前取引用关系：删除后就查不到了（规范 3.7.3 的 affectedIds 语义）
        List<Integer> affectedIds = (photo.getUrl() == null || photo.getUrl().isBlank())
                ? List.of()
                : nullSafeList(photoMapper.findAnniversaryIdsByBgImage(userId, photo.getUrl()));

        // 先删 OSS：失败抛 RuntimeException（→ 500），事务回滚，数据库不被修改
        ossUtil.delete(photo.getKey());

        int deleted = photoMapper.deleteByKeyAndUser(photo.getKey(), userId);
        if (deleted == 0) {
            // 极端并发：查到时还在、删时已被另一请求删掉；OSS 已删，按幂等成功处理
            log.warn("删除照片时记录已被并发删除 userId={} key={}", userId, photo.getKey());
        } else if (!affectedIds.isEmpty()) {
            int cleared = photoMapper.clearBgImageByIds(userId, affectedIds);
            log.info("照片删除成功 userId={} key={} 清空 bg_image 的纪念日数={}",
                    userId, photo.getKey(), cleared);
        } else {
            log.info("照片删除成功 userId={} key={}（无纪念日引用）", userId, photo.getKey());
        }
        return new DeletePhotoResponse(affectedIds);
    }

    // ------------------------------------------------------------------
    // 校验与工具方法
    // ------------------------------------------------------------------

    /**
     * 按规范顺序校验：文件非空 → 大小 ≤ 上限 → Content-Type 白名单 → 魔数与声明一致。
     *
     * @return 嗅探出的真实图片类型（用于生成 OSS 对象扩展名）
     */
    private ImageTypeDetector.ImageType validateAndDetect(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw BizException.badRequest(MSG_FILE_REQUIRED);
        }
        long maxSize = resolveMaxImageSize();
        if (file.getSize() > maxSize) {
            throw BizException.badRequest(MSG_FILE_TOO_LARGE);
        }
        String declaredType = normalizeContentType(file.getContentType());
        if (!ALLOWED_CONTENT_TYPES.contains(declaredType)) {
            log.warn("上传文件 Content-Type 不在白名单 declaredType={}", declaredType);
            throw BizException.badRequest(MSG_UNSUPPORTED_TYPE);
        }
        ImageTypeDetector.ImageType detected = detectByMagic(file);
        if (detected == null || !detected.mimeType().equals(declaredType)) {
            log.warn("上传文件魔数与声明类型不一致 declaredType={} detected={}", declaredType, detected);
            throw BizException.badRequest(MSG_UNSUPPORTED_TYPE);
        }
        return detected;
    }

    /** 读文件头 12 字节做魔数嗅探；读取流失败属于服务端异常（→ 500）。 */
    private ImageTypeDetector.ImageType detectByMagic(MultipartFile file) {
        byte[] header = new byte[ImageTypeDetector.HEADER_LENGTH];
        int read;
        try (InputStream inputStream = file.getInputStream()) {
            read = inputStream.readNBytes(header, 0, header.length);
        } catch (IOException e) {
            log.error("读取上传文件头部失败 name={} size={}", file.getOriginalFilename(), file.getSize(), e);
            throw new IllegalStateException("读取上传文件失败", e);
        }
        byte[] actualHeader = (read == header.length) ? header : Arrays.copyOf(header, read);
        return ImageTypeDetector.detect(actualHeader);
    }

    /** 归一化 Content-Type：去空白、转小写、去掉 "; charset=..." 之类的参数。 */
    private static String normalizeContentType(String contentType) {
        if (contentType == null) {
            return "";
        }
        String normalized = contentType.trim().toLowerCase(Locale.ROOT);
        int separator = normalized.indexOf(';');
        return separator >= 0 ? normalized.substring(0, separator).trim() : normalized;
    }

    /** 上限优先用 oss.max-image-size（application.yaml 为 8388608），未配置回退 8MB。 */
    private long resolveMaxImageSize() {
        long configured = ossProperties.maxImageSize();
        return configured > 0 ? configured : DEFAULT_MAX_IMAGE_SIZE;
    }

    /** 原始文件名缺失时给个稳定默认名，避免 null 落库 / 序列化成 null。 */
    private static String resolveOriginalName(MultipartFile file) {
        String originalFilename = file.getOriginalFilename();
        return (originalFilename == null || originalFilename.isBlank()) ? "photo" : originalFilename.trim();
    }

    private static List<Integer> nullSafeList(List<Integer> values) {
        return values == null ? List.of() : values;
    }
}