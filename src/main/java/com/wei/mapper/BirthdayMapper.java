package com.wei.mapper;

import com.wei.pojo.Birthday;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.util.List;

/**
 * 生日表 {@code user.birthdays} 的数据访问层（注解 SQL，全部使用全限定表名）。
 *
 * <p>所有查询/更新/删除都带 {@code user_id} 条件，保证数据按 token 解析出的用户隔离，
 * 从 SQL 层杜绝水平越权（见 docs/接口规范.md 3.9）。
 *
 * <p>关于 {@code birthday} 列的读写：
 * <ul>
 *   <li>读：用 {@code DATE(birthday)} 抹掉 DATETIME 的时刻部分，确保稳定映射为
 *       {@link java.time.LocalDate}（库中写入时恒为当天 00:00:00，语义等价）；</li>
 *   <li>写：以 LocalDate 传参，MySQL 写入 DATETIME 列时自动补 {@code 00:00:00}，
 *       与规范要求的「按出生日当天 0 点存库」一致。</li>
 * </ul>
 */
@Mapper
public interface BirthdayMapper {

    /**
     * 按 id + user_id 查询单条生日（用于更新前校验归属）。
     *
     * @param id     生日主键
     * @param userId 当前登录用户 id
     * @return 匹配记录；不存在或属于他人时返回 null
     */
    @Select("""
            select id, user_id, DATE(birthday) as birthday, created_at, updated_at
            from user.birthdays
            where id = #{id} and user_id = #{userId}
            """)
    Birthday findByIdAndUserId(@Param("id") Integer id, @Param("userId") Integer userId);

    /**
     * 查询当前用户的生日列表：按 birthday 升序，同日按 id 升序（规范 3.9.4）。
     *
     * @param userId 当前登录用户 id
     * @return 生日列表；无数据时为空列表
     */
    @Select("""
            select id, user_id, DATE(birthday) as birthday, created_at, updated_at
            from user.birthdays
            where user_id = #{userId}
            order by birthday asc, id asc
            """)
    List<Birthday> listByUserId(@Param("userId") Integer userId);

    /**
     * 新增生日；主键回填到 {@code birthday.id}（规范 3.9.3 成功需返回 id）。
     */
    @Insert("""
            insert into user.birthdays (user_id, birthday, created_at, updated_at)
            values (#{userId}, #{birthday}, #{createdAt}, #{updatedAt})
            """)
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insert(Birthday birthday);

    /**
     * 按 id + user_id 更新 birthday 与 updated_at（createdAt 不覆盖）。
     *
     * @return 影响行数；0 表示记录不存在或属于他人
     */
    @Update("""
            update user.birthdays
            set birthday = #{birthday}, updated_at = #{updatedAt}
            where id = #{id} and user_id = #{userId}
            """)
    int update(Birthday birthday);

    /**
     * 按 id + user_id 删除（规范 3.9.5，只能删自己的）。
     *
     * @return 影响行数；0 表示记录不存在或属于他人
     */
    @Delete("delete from user.birthdays where id = #{id} and user_id = #{userId}")
    int deleteByIdAndUserId(@Param("id") Integer id, @Param("userId") Integer userId);
}