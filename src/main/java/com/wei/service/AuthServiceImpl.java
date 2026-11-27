package com.wei.service;

import com.wei.dto.LoginRequest;
import com.wei.dto.LoginResponse;
import com.wei.dto.RegisterRequest;
import com.wei.dto.UserInfo;
import com.wei.dto.WelcomeRequest;
import com.wei.exception.BizException;
import com.wei.mapper.UserMapper;
import com.wei.pojo.User;
import com.wei.util.JwtUtil;
import com.wei.util.TurnstileClient;
import com.wei.util.UserContext;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * 认证业务实现（契约 3.1 登录 / 3.2 注册 / 3.3 当前用户 / 3.4 welcome）。
 *
 * <p>错误文案与 HTTP 状态码严格按规范：
 * 参数错误一律 400，账号或密码错误 400（且不区分原因，防账号枚举），人机验证失败 400。
 */
@Slf4j
@Service
public class AuthServiceImpl implements AuthService {

    /** 账号规则：纯数字，或标准邮箱（契约第四章 username 校验）。 */
    private static final Pattern USER_NAME_PATTERN =
            Pattern.compile("^(\\d+|[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,})$");

    private static final int USER_NAME_MIN = 2;
    private static final int USER_NAME_MAX = 50;
    private static final int PASSWORD_MIN = 6;
    private static final int NICK_NAME_MAX = 50;

    private final UserMapper userMapper;
    private final JwtUtil jwtUtil;
    private final BCryptPasswordEncoder passwordEncoder;
    private final TurnstileClient turnstileClient;

    public AuthServiceImpl(UserMapper userMapper,
                           JwtUtil jwtUtil,
                           BCryptPasswordEncoder passwordEncoder,
                           TurnstileClient turnstileClient) {
        this.userMapper = userMapper;
        this.jwtUtil = jwtUtil;
        this.passwordEncoder = passwordEncoder;
        this.turnstileClient = turnstileClient;
    }

    @Override
    public LoginResponse login(LoginRequest request) {
        // 双保险：注解已拦空值，Service 再做一次防御（可能被非 HTTP 入口调用）
        if (request == null
                || !StringUtils.hasText(request.userName())
                || !StringUtils.hasText(request.password())) {
            throw BizException.badRequest("请输入账号和密码");
        }

        String userName = request.userName().trim();
        // 登录同样携带 rtoken：启用 Turnstile 时先验人机，避免验证码被绕过；未启用时直接放行
        if (!turnstileClient.verify(extractRtoken(request.rtoken()))) {
            throw BizException.badRequest("人机验证失败，请重试");
        }
        User user = userMapper.findByUserName(userName);
        // 账号不存在与密码错误必须是同一文案，否则攻击者可枚举出系统内已有账号
        if (user == null || !passwordEncoder.matches(request.password(), user.getPassword())) {
            throw BizException.badRequest("账号或密码错误");
        }

        String token = jwtUtil.createToken(user.getId(), user.getUserName());
        // data 结构 {token, user:{...}}：前端 authStore.setAuth 直接消费，且不含 password
        return new LoginResponse(token, UserInfo.from(user));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public LoginResponse register(RegisterRequest request) {
        if (request == null
                || !StringUtils.hasText(request.userName())
                || !StringUtils.hasText(request.password())) {
            throw BizException.badRequest("请输入账号和密码");
        }

        String userName = request.userName().trim();
        // 先按长度与格式校验账号；格式不符统一提示"邮箱或纯数字"，不泄露更细的规则
        if (userName.length() < USER_NAME_MIN
                || userName.length() > USER_NAME_MAX
                || !USER_NAME_PATTERN.matcher(userName).matches()) {
            throw BizException.badRequest("账号需为邮箱或纯数字");
        }
        if (request.password().length() < PASSWORD_MIN) {
            throw BizException.badRequest("密码至少 6 位");
        }

        // 昵称可选：缺省取账号；显式传入则 trim 后不超过 50 字符
        String nickName = StringUtils.hasText(request.nickName())
                ? request.nickName().trim()
                : userName;
        if (nickName.length() > NICK_NAME_MAX) {
            throw BizException.badRequest("昵称不能超过 50 个字符");
        }

        // 注册前校验人机验证：未启用时 verify 直接放行；启用后缺少 rtoken 按失败处理
        if (!turnstileClient.verify(extractRtoken(request.rtoken()))) {
            throw BizException.badRequest("人机验证失败，请重试");
        }

        // 先查一次给出友好提示；并发下仍可能冲突，依靠唯一索引 + 兜底异常保证不 500
        if (userMapper.findByUserName(userName) != null) {
            throw BizException.badRequest("账号已存在");
        }

        User user = new User();
        user.setUserName(userName);
        user.setPassword(passwordEncoder.encode(request.password()));
        user.setNickName(nickName);
        // 头像缺省为空串（契约返回 avatar 为字符串，不返回 null）
        user.setAvatar("");
        // 截断到秒：数据库 creatTime 为 DATETIME(0)，若不截断，注册响应里的纳秒值会与随后
        // profile 回读值不一致（MySQL 对小数秒还会四舍五入），前端展示与测试断言都会抖动
        user.setCreatTime(LocalDateTime.now().truncatedTo(ChronoUnit.SECONDS));

        try {
            userMapper.insertUser(user);
        } catch (DuplicateKeyException e) {
            // 唯一索引兜底：并发注册同一账号时不能让 500 暴露给用户
            log.warn("注册账号并发冲突，userName={}", userName);
            throw BizException.badRequest("账号已存在");
        }

        // 插入后 id 已回填（useGeneratedKeys），可直接签发 token；注册即登录
        String token = jwtUtil.createToken(user.getId(), user.getUserName());
        return new LoginResponse(token, UserInfo.from(user));
    }

    @Override
    public UserInfo getProfile() {
        // 用户 id 只从 token 解析，忽略任何前端传入的 id，防止越权查看他人资料
        Integer userId = UserContext.requireUserId();
        User user = userMapper.findById(userId);
        if (user == null) {
            // token 有效但用户已被删除：明确 404，前端据此登出
            throw BizException.notFound("用户不存在");
        }
        return UserInfo.from(user);
    }

    @Override
    public void welcome(WelcomeRequest request) {
        // 兼容接口：仅在 Turnstile 开启且请求携带 rtoken 时校验，其余情况直接放行
        if (request != null && !turnstileClient.verify(extractRtoken(request.rtoken()))) {
            throw BizException.badRequest("人机验证失败，请重试");
        }
    }

    /**
     * 宽松提取 rtoken 字符串：兼容前端直接传字符串，或把 Vue ref 对象整体传上来的情况。
     */
    private String extractRtoken(Object rtoken) {
        if (rtoken instanceof String s) {
            return s;
        }
        if (rtoken instanceof Map<?, ?> map) {
            // Vue ref 对象序列化后真实值在 _value（无值时为 null）
            Object value = map.get("_value");
            if (value == null) {
                value = map.get("value");
            }
            return value == null ? null : String.valueOf(value);
        }
        return rtoken == null ? null : String.valueOf(rtoken);
    }
}