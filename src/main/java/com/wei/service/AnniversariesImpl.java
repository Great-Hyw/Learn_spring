package com.wei.service;

import com.wei.dto.CreateAnniversaryRequest;
import com.wei.dto.UpdateAnniversaryRequest;
import com.wei.exception.BizException;
import com.wei.mapper.AnniversariesMapper;
import com.wei.pojo.Anniversaries;
import com.wei.util.UserContext;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * 纪念日业务实现（docs/接口规范.md 3.4）。
 *
 * <p>校验分两层：
 * <ul>
 *   <li>jakarta validation 只在 DTO 上做「字段存在性」的基础校验（标题/日期/类型必填）；</li>
 *   <li>其余业务规则（trim 后长度、日期真实性与不得晚于今天、类型枚举、颜色格式、备注长度）
 *       全部在本类校验并抛 {@link BizException}，以保证返回规范要求的中文提示。</li>
 * </ul>
 *
 * <p>安全：任何读写都以 {@code UserContext.requireUserId()} 为归属条件，
 * 「不存在」与「他人数据」统一 404「纪念日不存在」，不泄露数据是否存在。
 */
@Slf4j
@Service
public class AnniversariesImpl implements AnniversariesService {

    /** type 允许的枚举值（规范 3.4.A）。 */
    private static final Set<String> ALLOWED_TYPES =
            Set.of("love", "meet", "proposal", "birthday", "festival", "travel", "gift", "custom");

    /** 颜色格式：必须是有 # 前缀的 6 位十六进制（规范 3.4.A）。 */
    private static final Pattern COLOR_PATTERN = Pattern.compile("^#[0-9a-fA-F]{6}$");

    /**
     * 严格日期格式：ISO_LOCAL_DATE 默认是 SMART 解析（会把 2026-02-30 顺延成 2026-02-28），
     * 必须显式改成 STRICT，才能让「不存在的日历日」直接抛 DateTimeParseException。
     */
    private static final DateTimeFormatter STRICT_DATE_FORMATTER =
            DateTimeFormatter.ISO_LOCAL_DATE.withResolverStyle(ResolverStyle.STRICT);

    private static final String DEFAULT_ICON = "⭐";
    private static final String DEFAULT_COLOR = "#ff6b9d";
    private static final int MAX_TITLE_LENGTH = 20;
    private static final int MAX_NOTE_LENGTH = 120;
    private static final String ERR_NOT_FOUND = "纪念日不存在";
    private static final String ERR_DATE_FORMAT = "日期格式不正确，应为 YYYY-MM-DD";

    private final AnniversariesMapper anniversariesMapper;

    /** 构造器注入（工程约定：final 字段 + 构造器，便于测试）。 */
    public AnniversariesImpl(AnniversariesMapper anniversariesMapper) {
        this.anniversariesMapper = anniversariesMapper;
    }

    @Override
    public List<Anniversaries> list() {
        Integer userId = UserContext.requireUserId();
        List<Anniversaries> anniversaries = anniversariesMapper.selectByUserId(userId);
        // 规范 3.4.2：无数据返回 []，绝不能是 null；行内不出现 userId/ikey（实体已无这些字段）
        if (anniversaries == null || anniversaries.isEmpty()) {
            return List.of();
        }
        anniversaries.forEach(this::normalize);
        return anniversaries;
    }

    @Override
    public Anniversaries getById(Integer id) {
        Integer userId = UserContext.requireUserId();
        Anniversaries anniversary = anniversariesMapper.selectByIdAndUserId(id, userId);
        if (anniversary == null) {
            // 不存在与越权同样返回 404，避免通过状态码差异探测他人数据
            throw BizException.notFound(ERR_NOT_FOUND);
        }
        return normalize(anniversary);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Anniversaries create(CreateAnniversaryRequest request) {
        if (request == null) {
            throw BizException.badRequest("请求参数格式错误");
        }
        Integer userId = UserContext.requireUserId();

        // createdAt = updatedAt = now，全部服务端生成；请求体误传的 id/userId/createdAt/updatedAt 无字段可承接
        LocalDateTime now = LocalDateTime.now();
        Anniversaries anniversary = new Anniversaries();
        anniversary.setTitle(requireTitle(request.getTitle()));
        anniversary.setDate(requireDate(request.getDate()));
        anniversary.setType(requireType(request.getType()));
        anniversary.setIcon(resolveIcon(request.getIcon()));
        anniversary.setColor(resolveColor(request.getColor()));
        anniversary.setIsYearly(Boolean.TRUE.equals(request.getIsYearly()));
        anniversary.setNote(resolveNote(request.getNote()));
        // 规范 3.4.3：新建接口不设置背景图，固定空串；即使请求体传了 bgImage 也忽略
        anniversary.setBgImage("");
        anniversary.setCreatedAt(now);
        anniversary.setUpdatedAt(now);

        anniversariesMapper.insertAnniversary(userId, anniversary);
        log.info("新建纪念日成功 id={} userId={}", anniversary.getId(), userId);
        return normalize(anniversary);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Anniversaries update(Integer id, UpdateAnniversaryRequest request) {
        if (request == null) {
            throw BizException.badRequest("请求参数格式错误");
        }
        Integer userId = UserContext.requireUserId();

        // 先按 id + user_id 查一次：不存在或他人数据直接 404，后续校验不做无谓工作
        Anniversaries existing = anniversariesMapper.selectByIdAndUserId(id, userId);
        if (existing == null) {
            throw BizException.notFound(ERR_NOT_FOUND);
        }

        // 只为「请求体中实际传了」的字段构建 patch：null 代表未传，XML 中 <if> 跳过，数据库保持原值。
        // 这样「只传 bgImage」只会更新 bg_image，标题/日期/类型/备注等其它列不会有任何变化。
        Anniversaries patch = new Anniversaries();
        if (request.getTitle() != null) {
            patch.setTitle(requireTitle(request.getTitle()));
        }
        if (request.getDate() != null) {
            patch.setDate(requireDate(request.getDate()));
        }
        if (request.getType() != null) {
            patch.setType(requireType(request.getType()));
        }
        if (request.getIcon() != null) {
            patch.setIcon(resolveIcon(request.getIcon()));
        }
        if (request.getColor() != null) {
            patch.setColor(resolveColor(request.getColor()));
        }
        if (request.getIsYearly() != null) {
            patch.setIsYearly(request.getIsYearly());
        }
        if (request.getNote() != null) {
            patch.setNote(resolveNote(request.getNote()));
        }
        if (request.getBgImage() != null) {
            // 允许显式传 "" 清除背景图；不传则保持原背景图（场景2：背景不能被清空）
            patch.setBgImage(request.getBgImage());
        }

        LocalDateTime now = LocalDateTime.now();
        int updated = anniversariesMapper.updateAnniversary(id, userId, patch, now);
        if (updated == 0) {
            // 预查询与更新之间被并发删除：同样按不存在处理
            throw BizException.notFound(ERR_NOT_FOUND);
        }
        log.info("更新纪念日成功 id={} userId={}", id, userId);

        // 规范 3.4.4：返回更新后的完整最新对象（含刷新后的 updatedAt）
        Anniversaries latest = anniversariesMapper.selectByIdAndUserId(id, userId);
        if (latest == null) {
            throw BizException.notFound(ERR_NOT_FOUND);
        }
        return normalize(latest);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void delete(Integer id) {
        Integer userId = UserContext.requireUserId();
        int deleted = anniversariesMapper.deleteByIdAndUserId(id, userId);
        if (deleted == 0) {
            throw BizException.notFound(ERR_NOT_FOUND);
        }
        // 规范 3.4.5：只删数据库记录，绝不删除 OSS 图片 —— 背景图可能被多个纪念日共用，
        // 照片资源的清理由 photo 模块按引用情况统一处理。
        log.info("删除纪念日成功 id={} userId={}", id, userId);
    }

    // ---------------------------------------------------------------- 校验与兜底

    /** 标题：trim 后 1–20 字符；入库/返回都用 trim 后的值（规范 3.4.3）。 */
    private String requireTitle(String title) {
        String trimmed = title == null ? "" : title.trim();
        if (trimmed.isEmpty()) {
            throw BizException.badRequest("标题不能为空");
        }
        if (trimmed.length() > MAX_TITLE_LENGTH) {
            throw BizException.badRequest("标题不能超过 20 个字符");
        }
        return trimmed;
    }

    /** 日期：必填、严格 YYYY-MM-DD 的真实日历日、不得晚于今天（规范 3.4.3）。 */
    private LocalDate requireDate(String date) {
        if (date == null || date.isBlank()) {
            // 规范只区分「格式不正确」与「晚于今天」；缺失按格式错误给出可操作提示
            throw BizException.badRequest(ERR_DATE_FORMAT);
        }
        LocalDate parsed;
        try {
            // STRICT 解析：2026-02-30 / 2026-13-01 等不存在的日期必须被拒绝，不能被顺延
            parsed = LocalDate.parse(date, STRICT_DATE_FORMATTER);
        } catch (DateTimeParseException e) {
            log.warn("纪念日日期格式非法: {}", date);
            throw BizException.badRequest(ERR_DATE_FORMAT);
        }
        if (parsed.isAfter(LocalDate.now())) {
            throw BizException.badRequest("日期不能晚于今天");
        }
        return parsed;
    }

    /** 类型：必填且只能是 8 个枚举值之一。 */
    private String requireType(String type) {
        String trimmed = type == null ? "" : type.trim();
        if (!ALLOWED_TYPES.contains(trimmed)) {
            log.warn("纪念日类型非法: {}", type);
            throw BizException.badRequest("类型不合法");
        }
        return trimmed;
    }

    /** 图标：未传或空白用缺省 "⭐"。 */
    private String resolveIcon(String icon) {
        return icon == null || icon.isBlank() ? DEFAULT_ICON : icon;
    }

    /** 颜色：未传用缺省 "#ff6b9d"；传了就必须匹配 ^#[0-9a-fA-F]{6}$。 */
    private String resolveColor(String color) {
        if (color == null) {
            return DEFAULT_COLOR;
        }
        if (!COLOR_PATTERN.matcher(color).matches()) {
            log.warn("纪念日颜色格式非法: {}", color);
            throw BizException.badRequest("颜色格式不正确");
        }
        return color;
    }

    /** 备注：未传用 ""；传了则 ≤120 字符。 */
    private String resolveNote(String note) {
        if (note == null) {
            return "";
        }
        if (note.length() > MAX_NOTE_LENGTH) {
            throw BizException.badRequest("备注不能超过 120 个字符");
        }
        return note;
    }

    /**
     * 响应兜底（规范 3.4.A）：note / bgImage 无值时必须为 ""，不能是 null；
     * icon / color 历史数据可能为空，同样补缺省值，避免前端渲染异常。
     */
    private Anniversaries normalize(Anniversaries anniversary) {
        if (anniversary.getNote() == null) {
            anniversary.setNote("");
        }
        if (anniversary.getBgImage() == null) {
            anniversary.setBgImage("");
        }
        if (anniversary.getIcon() == null || anniversary.getIcon().isBlank()) {
            anniversary.setIcon(DEFAULT_ICON);
        }
        if (anniversary.getColor() == null) {
            anniversary.setColor(DEFAULT_COLOR);
        }
        return anniversary;
    }
}