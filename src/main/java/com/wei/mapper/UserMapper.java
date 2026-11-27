package com.wei.mapper;

import com.wei.pojo.User;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

/**
 * 用户表 {@code user.tb_use} 的数据访问。
 *
 * <p>规范要点：
 * <ul>
 *   <li>表名必须用全限定名 {@code user.tb_use}（库名 user，历史遗留表名 tb_use）；</li>
 *   <li>列名沿用库中现状：user_name / password / nick_name / avatar / creatTime；</li>
 *   <li>主键由数据库自增，注册插入后必须回填 id，才能立即签发 token（契约 3.2）；</li>
 *   <li>部分更新（只改昵称或只改头像）用动态 SQL，未传的字段保持原值；</li>
 *   <li>所有更新以 id 为条件，id 只来自 token 解析出的当前用户，杜绝越权。</li>
 * </ul>
 */
@Mapper
public interface UserMapper {

    /** 查询列：刻意不查 updateTime / update_time（历史库列名两种写法都存在，且业务不需要）。 */
    String BASE_COLUMNS = "id, user_name, password, nick_name, avatar, creatTime";

    /** 按账号查用户（登录、注册判重使用）。 */
    @Select("SELECT " + BASE_COLUMNS + " FROM user.tb_use WHERE user_name = #{userName}")
    User findByUserName(@Param("userName") String userName);

    /** 按主键查用户（profile / 改密使用，id 来自 token）。 */
    @Select("SELECT " + BASE_COLUMNS + " FROM user.tb_use WHERE id = #{id}")
    User findById(@Param("id") Integer id);

    /** 新增用户；useGeneratedKeys 回填自增 id，供注册成功后立即签发 token。 */
    @Insert("INSERT INTO user.tb_use (user_name, password, nick_name, avatar, creatTime) "
            + "VALUES (#{userName}, #{password}, #{nickName}, #{avatar}, #{creatTime})")
    @Options(useGeneratedKeys = true, keyProperty = "id", keyColumn = "id")
    int insertUser(User user);

    /**
     * 部分更新资料：nickName / avatar 为 null 表示不修改。
     * avatar 传空串表示清空头像；<set> 会自动去掉多余逗号。
     */
    @Update({"<script>",
            "UPDATE user.tb_use",
            "<set>",
            "<if test='nickName != null'>nick_name = #{nickName},</if>",
            "<if test='avatar != null'>avatar = #{avatar},</if>",
            "</set>",
            "WHERE id = #{id}",
            "</script>"})
    int updateProfile(@Param("id") Integer id,
                      @Param("nickName") String nickName,
                      @Param("avatar") String avatar);

    /** 只更新密码哈希（明文绝不入库）。 */
    @Update("UPDATE user.tb_use SET password = #{password} WHERE id = #{id}")
    int updatePassword(@Param("id") Integer id, @Param("password") String password);
}