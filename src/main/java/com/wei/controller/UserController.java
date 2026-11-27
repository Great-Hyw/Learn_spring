package com.wei.controller;

import com.wei.common.ApiPaths;
import com.wei.common.Result;
import com.wei.dto.ChangePasswordRequest;
import com.wei.dto.UpdateProfileRequest;
import com.wei.dto.UserInfo;
import com.wei.service.UserService;
import com.wei.util.TokenCookie;
import com.wei.util.UserContext;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

/**
 * 用户资料接口（契约 3.10.1 更新资料 / 3.10.2 修改密码）。
 *
 * <p>当前用户身份只来自 token（UserContext.requireUserId），请求体里不接受也不信任任何
 * userId/id 字段，从入口避免水平越权；路径同时注册裸路径与 /api 前缀。
 * 首期不实现 PUT /user/preferences（数据库无 preferences 表），故本控制器没有该映射。
 */
@Slf4j
@RestController
public class UserController {

    private final UserService userService;
    private final TokenCookie tokenCookie;

    public UserController(UserService userService, TokenCookie tokenCookie) {
        this.userService = userService;
        this.tokenCookie = tokenCookie;
    }

    /** 部分更新资料：未传字段保持原值，avatar 空串表示清空；200 返回完整用户信息。 */
    @PutMapping({ApiPaths.USER_PROFILE, ApiPaths.USER_PROFILE_API})
    public ResponseEntity<Result> updateProfile(@Valid @RequestBody UpdateProfileRequest request) {
        Integer userId = UserContext.requireUserId();
        return ResponseEntity.ok(Result.success(
                UserInfo.from(userService.updateProfile(userId, request.nickName(), request.avatar()))));
    }

    /**
     * 修改密码：原密码校验失败 400「原密码错误」；成功 200 data null。
     * 成功后立即清除登录 Cookie（契约要求“改密即前端登出”），旧 token 虽未吊销但浏览器不再携带。
     */
    @PutMapping({ApiPaths.USER_PASSWORD, ApiPaths.USER_PASSWORD_API})
    public ResponseEntity<Result> changePassword(@Valid @RequestBody ChangePasswordRequest request,
                                                 HttpServletResponse response) {
        Integer userId = UserContext.requireUserId();
        userService.changePassword(userId, request.oldPassword(), request.newPassword());
        tokenCookie.clear(response);
        return ResponseEntity.ok(Result.success());
    }
}