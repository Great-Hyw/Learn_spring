package com.wei.mapper;

import com.wei.pojo.Anniversaries;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 纪念日数据访问（表 {@code user.anneriversaries}，表名拼写为历史遗留，不可更改）。
 *
 * <p>安全约定（docs/接口规范.md 3.4）：所有 SQL 都必须带 {@code user_id} 条件，
 * 防止越权读写他人数据；因此本 Mapper 不提供「只按 id」查询/更新/删除的方法。
 *
 * <p>实现方式：简单语句用注解 SQL；PUT 的「动态部分更新」因字段多、条件分支多，
 * 放在 {@code resources/mapper/AnniversariesMapper.xml}（语句 id 与方法名一致且方法上无注解）。
 */
@Mapper
public interface AnniversariesMapper {

    /**
     * 查询当前用户全部纪念日：date 升序，同日按 id 升序（规范 3.4.2）。
     * 不查询 user_id —— 响应实体不含该字段。
     */
    @Select("""
            SELECT id, title, `date`, `type`, icon, color, is_yearly, note, bg_image, created_at, updated_at
            FROM user.anneriversaries
            WHERE user_id = #{userId}
            ORDER BY `date` ASC, id ASC
            """)
    List<Anniversaries> selectByUserId(@Param("userId") Integer userId);

    /**
     * 按 id + user_id 查询单条：查不到即「不存在或不属于当前用户」，
     * Service 统一转 404「纪念日不存在」，不暴露归属差异（防枚举探测）。
     */
    @Select("""
            SELECT id, title, `date`, `type`, icon, color, is_yearly, note, bg_image, created_at, updated_at
            FROM user.anneriversaries
            WHERE id = #{id} AND user_id = #{userId}
            """)
    Anniversaries selectByIdAndUserId(@Param("id") Integer id, @Param("userId") Integer userId);

    /**
     * 新建纪念日。id 由数据库自增生成（不回填客户端 id）；created_at/updated_at 由 Service 生成。
     * useGeneratedKeys + 嵌套 keyProperty="anniversary.id"：MyBatis 3.5.x 的
     * Jdbc3KeyGenerator 支持 ParamMap 嵌套属性回填，插入后实体的 id 即为新主键。
     */
    @Insert("""
            INSERT INTO user.anneriversaries
                (user_id, title, `date`, `type`, icon, color, is_yearly, note, bg_image, created_at, updated_at)
            VALUES
                (#{userId}, #{anniversary.title}, #{anniversary.date}, #{anniversary.type},
                 #{anniversary.icon}, #{anniversary.color}, #{anniversary.isYearly}, #{anniversary.note},
                 #{anniversary.bgImage}, #{anniversary.createdAt}, #{anniversary.updatedAt})
            """)
    @Options(useGeneratedKeys = true, keyProperty = "anniversary.id")
    int insertAnniversary(@Param("userId") Integer userId, @Param("anniversary") Anniversaries anniversary);

    /**
     * 部分更新：只更新 {@code anniversary} 中非 null 的字段，未传字段保持数据库原值；
     * updated_at 无条件刷新。SQL 见 AnniversariesMapper.xml。
     *
     * @return 影响行数，0 表示「不存在或不属于当前用户」
     */
    int updateAnniversary(@Param("id") Integer id,
                          @Param("userId") Integer userId,
                          @Param("anniversary") Anniversaries anniversary,
                          @Param("updatedAt") LocalDateTime updatedAt);

    /**
     * 按 id + user_id 删除，天然防越权。
     *
     * @return 影响行数，0 表示「不存在或不属于当前用户」
     */
    @Delete("DELETE FROM user.anneriversaries WHERE id = #{id} AND user_id = #{userId}")
    int deleteByIdAndUserId(@Param("id") Integer id, @Param("userId") Integer userId);
}