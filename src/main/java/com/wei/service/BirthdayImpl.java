package com.wei.service;

import com.wei.dto.BirthdayRequest;
import com.wei.exception.BizException;
import com.wei.mapper.BirthdayMapper;
import com.wei.pojo.Birthday;
import com.wei.util.UserContext;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;
import java.time.temporal.ChronoUnit;
import java.util.List;

/**
 * 生日业务实现（见 docs/接口规范.md 3.9）。
 *
 * <p>实现要点：
 * <ul>
 *   <li>userId 只从 {@link UserContext#requireUserId()}（token）取，绝不信任请求体；</li>
 *   <li>日期用 {@code ISO_LOCAL_DATE + ResolverStyle.STRICT} 严格解析：
 *       既拒绝 2026/02/30 这类日历上不存在的日期，也拒绝 {@code 2026-2-3} 这类非规范写法；</li>
 *   <li>格式错误或晚于今天 → 400「生日不合法」；更新/删除的资源不存在或属于他人 →
 *       404「生日不存在」（不暴露归属差异）；</li>
 *   <li>多写操作加 {@code @Transactional(rollbackFor = Exception.class)}，保证异常时回滚。</li>
 * </ul>
 */
@Service
@Slf4j
public class BirthdayImpl implements BirthdayService {

    /**
     * 严格日期解析器：ISO_LOCAL_DATE 使用 {@code uuuu-MM-dd}（proleptic year），
     * 配合 STRICT 后 "2026-02-30" 会直接抛 DateTimeParseException，而不是被宽松修正为 02-28。
     */
    private static final DateTimeFormatter BIRTHDAY_FORMATTER =
            DateTimeFormatter.ISO_LOCAL_DATE.withResolverStyle(ResolverStyle.STRICT);

    /** 规范统一文案：格式错误 / 缺失 / 晚于今天。 */
    private static final String MESSAGE_INVALID_BIRTHDAY = "生日不合法";

    /** 规范统一文案：记录不存在或属于其他用户。 */
    private static final String MESSAGE_BIRTHDAY_NOT_FOUND = "生日不存在";

    private final BirthdayMapper birthdayMapper;

    public BirthdayImpl(BirthdayMapper birthdayMapper) {
        this.birthdayMapper = birthdayMapper;
    }

    @Override
    public List<Birthday> list() {
        Integer userId = UserContext.requireUserId();
        // 排序在 SQL 中完成：birthday 升序，同日按 id 升序（规范 3.9.4）
        return birthdayMapper.listByUserId(userId);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Birthday saveOrUpdate(BirthdayRequest request) {
        Integer userId = UserContext.requireUserId();
        LocalDate birthday = parseBirthday(request.getBirthday());
        // DDL 中 DATETIME 为秒级精度，统一截断到秒，保证响应值与库内值完全一致
        LocalDateTime now = LocalDateTime.now().truncatedTo(ChronoUnit.SECONDS);

        if (request.getId() == null) {
            // 新增：createdAt = updatedAt = now，主键由 useGeneratedKeys 回填
            Birthday entity = new Birthday();
            entity.setUserId(userId);
            entity.setBirthday(birthday);
            entity.setCreatedAt(now);
            entity.setUpdatedAt(now);
            int rows = birthdayMapper.insert(entity);
            if (rows != 1) {
                // 插入失败属于服务端异常，交由全局兜底转为 500，不暴露内部细节
                throw new IllegalStateException("新增生日失败，影响行数=" + rows);
            }
            log.info("新增生日成功 id={} userId={}", entity.getId(), userId);
            return entity;
        }

        // 更新：先按 id + user_id 查，查不到即 404（含他人记录，不区分归属）
        Birthday existing = birthdayMapper.findByIdAndUserId(request.getId(), userId);
        if (existing == null) {
            throw BizException.notFound(MESSAGE_BIRTHDAY_NOT_FOUND);
        }
        existing.setBirthday(birthday);
        existing.setUpdatedAt(now);
        int rows = birthdayMapper.update(existing);
        if (rows == 0) {
            // 并发删除等极端情况下更新影响 0 行，同样按不存在处理
            throw BizException.notFound(MESSAGE_BIRTHDAY_NOT_FOUND);
        }
        log.info("更新生日成功 id={} userId={}", existing.getId(), userId);
        return existing;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void delete(Integer id) {
        Integer userId = UserContext.requireUserId();
        if (id == null) {
            throw BizException.notFound(MESSAGE_BIRTHDAY_NOT_FOUND);
        }
        // 一条 SQL 同时限定 id 与 user_id：属于他人时影响行数为 0 → 404
        int rows = birthdayMapper.deleteByIdAndUserId(id, userId);
        if (rows == 0) {
            throw BizException.notFound(MESSAGE_BIRTHDAY_NOT_FOUND);
        }
        log.info("删除生日成功 id={} userId={}", id, userId);
    }

    /**
     * 严格解析 {@code YYYY-MM-DD} 并校验不晚于今天。
     *
     * @param raw 请求体中的生日字符串（可能为 null，做防御性判断）
     * @return 合法生日日期
     * @throws BizException 格式非法 / 日期不存在 / 晚于今天 → 400「生日不合法」
     */
    private LocalDate parseBirthday(String raw) {
        if (raw == null || raw.isBlank()) {
            throw BizException.badRequest(MESSAGE_INVALID_BIRTHDAY);
        }
        LocalDate birthday;
        try {
            birthday = LocalDate.parse(raw, BIRTHDAY_FORMATTER);
        } catch (DateTimeParseException e) {
            // 格式不是 YYYY-MM-DD，或日期本身不存在（如 2026-02-30）
            log.warn("生日格式非法: {}", raw);
            throw BizException.badRequest(MESSAGE_INVALID_BIRTHDAY);
        }
        if (birthday.isAfter(LocalDate.now())) {
            // 未来日期不合法；今天允许（当天出生场景）
            log.warn("生日晚于今天: {}", raw);
            throw BizException.badRequest(MESSAGE_INVALID_BIRTHDAY);
        }
        return birthday;
    }
}