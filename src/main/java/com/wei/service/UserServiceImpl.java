package com.wei.service;

import com.wei.exception.BizException;
import com.wei.mapper.UserMapper;
import com.wei.pojo.User;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.Base64;
import java.util.regex.Pattern;

/**
 * 用户资料业务实现（契约 3.10.1 更新资料 / 3.10.2 修改密码）。
 *
 * <p>所有写操作都以 token 解析出的 userId 为准；前端 body 里的 userId/id 一律忽略。
 */
@Slf4j
@Service
public class UserServiceImpl implements UserService {

    /** 头像必须是 dataURL 形式的 jpeg/png/webp（契约 3.10.1 安全约束，禁止外链）。 */
    private static final Pattern AVATAR_PATTERN =
            Pattern.compile("^data:image/(jpeg|png|webp);base64,([A-Za-z0-9+/=]+)$");

    /** 头像解码后上限 512KB，防止把大文件塞进数据库和响应体。 */
    private static final int AVATAR_MAX_BYTES = 512 * 1024;

    private static final int NICK_NAME_MIN = 2;
    private static final int NICK_NAME_MAX = 20;
    private static final int PASSWORD_MIN = 6;

    private final UserMapper userMapper;
    private final BCryptPasswordEncoder passwordEncoder;

    public UserServiceImpl(UserMapper userMapper, BCryptPasswordEncoder passwordEncoder) {
        this.userMapper = userMapper;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public User updateProfile(Integer userId, String nickName, String avatar) {
        requireUser(userId);

        // 部分更新语义：null = 不修改；昵称若传出则必须 trim 后 2-20 个字符
        String finalNickName = null;
        if (nickName != null) {
            finalNickName = nickName.trim();
            if (finalNickName.length() < NICK_NAME_MIN || finalNickName.length() > NICK_NAME_MAX) {
                throw BizException.badRequest("昵称需要 2-20 个字符");
            }
        }

        // avatar = "" 表示清空；非空则必须是合法 dataURL 且解码后 ≤512KB
        String finalAvatar = null;
        if (avatar != null) {
            if (avatar.isEmpty()) {
                finalAvatar = "";
            } else {
                validateAvatar(avatar);
                finalAvatar = avatar;
            }
        }

        // 两个字段都没传时直接返回当前资料，避免无意义的 UPDATE
        if (finalNickName != null || finalAvatar != null) {
            userMapper.updateProfile(userId, finalNickName, finalAvatar);
        }

        // 重新查询返回数据库中的最终值，保证响应与真实存储一致（含换头像场景）
        return requireUser(userId);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void changePassword(Integer userId, String oldPassword, String newPassword) {
        User current = requireUser(userId);

        // 原密码用 BCrypt 校验（数据库中只存哈希，不可逆）。
        // 防御空值：BCryptPasswordEncoder.matches(null, ...) 会抛 IllegalArgumentException 变 500，
        // 这里按业务口径统一返回 400；正常请求已被 @NotBlank 拦在控制器层
        if (!StringUtils.hasText(oldPassword)
                || !passwordEncoder.matches(oldPassword, current.getPassword())) {
            throw BizException.badRequest("原密码错误");
        }
        if (newPassword == null || newPassword.length() < PASSWORD_MIN) {
            throw BizException.badRequest("新密码至少 6 位");
        }

        userMapper.updatePassword(userId, passwordEncoder.encode(newPassword));
        // 按契约不在此处吊销 token：前端收到成功后自行登出，服务端无黑名单设施
        log.info("用户修改密码成功，userId={}", userId);
    }

    /** 头像格式 + 大小校验：先正则后 Base64 解码，两者都通过才允许入库。 */
    private void validateAvatar(String avatar) {
        var matcher = AVATAR_PATTERN.matcher(avatar);
        if (!matcher.matches()) {
            throw BizException.badRequest("头像格式不合法");
        }
        try {
            // 用解码后的真实字节数判断大小，避免仅靠字符串长度被绕过
            byte[] bytes = Base64.getDecoder().decode(matcher.group(2));
            if (bytes.length > AVATAR_MAX_BYTES) {
                throw BizException.badRequest("头像格式不合法");
            }
        } catch (IllegalArgumentException e) {
            throw BizException.badRequest("头像格式不合法");
        }
    }

    /** 统一"用户必须存在"的判定：token 合法但用户被删时返回 404。 */
    private User requireUser(Integer userId) {
        User user = userMapper.findById(userId);
        if (user == null) {
            throw BizException.notFound("用户不存在");
        }
        return user;
    }
}