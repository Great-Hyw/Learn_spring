package com.wei.pojo;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * 用户实体，对应 {@code user.tb_use}。
 *
 * <p>契约要点（docs/接口规范.md 2.1 / 3.1 / 3.10）：
 * <ul>
 *   <li>password 只允许反序列化（登录/注册请求可带明文），序列化时绝不输出：
 *       用 WRITE_ONLY 而不是 @JsonIgnore，否则请求体里的密码也会被忽略，登录直接失效；</li>
 *   <li>响应一律使用 dto.UserInfo（不含 password），本实体不直接作为响应体；</li>
 *   <li>token 由 JwtUtil 现签发，不再塞进实体字段，避免“实体即响应”时泄漏。</li>
 * </ul>
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class User {

    private Integer id;

    private String userName;

    /**
     * 只允许反序列化（登录/注册请求可带明文密码），序列化时绝不输出。
     * 用 WRITE_ONLY 而不是 @JsonIgnore：@JsonIgnore 会连请求体里的密码一起忽略，导致登录失败。
     */
    @JsonProperty(access = JsonProperty.Access.WRITE_ONLY)
    private String password;

    private String nickName;

    private String avatar;

    private LocalDateTime creatTime;

    private LocalDateTime updateTime;

    /** 固定不输出密码（账号本身非敏感，保留便于排障）。 */
    @Override
    public String toString() {
        return "User{" +
                "id=" + id +
                ", userName='" + userName + '\'' +
                ", nickName='" + nickName + '\'' +
                ", avatar=" + (avatar == null ? "null" : (avatar.isEmpty() ? "''" : "<" + avatar.length() + " chars>")) +
                ", creatTime=" + creatTime +
                ", updateTime=" + updateTime +
                '}';
    }
}