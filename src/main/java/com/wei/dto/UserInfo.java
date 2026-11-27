package com.wei.dto;

import com.wei.pojo.User;

import java.time.LocalDateTime;

/**
 * 响应中的用户信息（契约 3.3 / 3.10.1）。
 *
 * <p>只暴露 id / userName / nickName / avatar / creatTime，永不包含 password；
 * 数据库中昵称、头像可能为 null，这里统一归一化为空串，保证前端拿到的是稳定字符串。
 */
public record UserInfo(
        Integer id,
        String userName,
        String nickName,
        String avatar,
        LocalDateTime creatTime
) {

    /** 归一化可空文本字段：数据库历史数据可能是 null。 */
    public UserInfo {
        nickName = nickName == null ? "" : nickName;
        avatar = avatar == null ? "" : avatar;
    }

    /** 实体 -> 响应 DTO，集中做字段裁剪，避免各处误把 password 带出。 */
    public static UserInfo from(User user) {
        return new UserInfo(
                user.getId(),
                user.getUserName(),
                user.getNickName(),
                user.getAvatar(),
                user.getCreatTime());
    }
}