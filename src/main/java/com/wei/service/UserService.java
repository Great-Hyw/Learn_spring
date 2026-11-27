package com.wei.service;

import com.wei.pojo.User;

/**
 * 用户资料业务：更新资料 / 修改密码。
 *
 * <p>当前用户 id 由调用方从 token 解析后传入（UserContext），本接口不接收前端 userId，
 * 从入口就杜绝越权改他人资料。
 */
public interface UserService {

    /**
     * 部分更新资料：未传字段保持原值，返回更新后的完整用户信息。
     *
     * @param userId   当前登录用户 id（来自 token）
     * @param nickName 昵称，null 表示不修改
     * @param avatar   头像 dataURL，null 表示不修改，空串表示清空
     */
    User updateProfile(Integer userId, String nickName, String avatar);

    /** 修改密码：校验原密码，入库新密码哈希。 */
    void changePassword(Integer userId, String oldPassword, String newPassword);
}