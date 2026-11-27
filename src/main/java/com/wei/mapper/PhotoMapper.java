package com.wei.mapper;

import com.wei.pojo.Photo;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.util.List;

/**
 * 照片数据访问（表 {@code user.photo}）。
 *
 * <p>规范依据（docs/接口规范.md 3.5–3.7）与工程约束：
 * <ul>
 *   <li><b>所有 SQL 都带 user_id 条件</b>：隔离用户数据，绝不靠前端传入的 userId 过滤；</li>
 *   <li>keyset 分页以自增 {@code id} 倒序为游标（不用 offset，也不按 created_at 排序）；</li>
 *   <li>列 {@code _key} 显式别名为 {@code key}（{@code KEY} 是 MySQL 保留字），
 *       {@code user_id}→{@code userId}、{@code created_at}→{@code createdAt}；</li>
 *   <li>全部用注解 SQL，并已删除 {@code resources/mapper/PhotoMapper.xml}，
 *       避免 XML 语句与注解方法同名导致 "Mapped Statements collection already contains value"；</li>
 *   <li>清空纪念日 bg_image 的 SQL 放在本 Mapper（不动纪念日模块文件），
 *       且同样限定 {@code user_id}，防止误清他人数据。</li>
 * </ul>
 */
@Mapper
public interface PhotoMapper {

    /** 通用列清单：显式别名保证 {@link Photo} 字段能稳定映射。 */
    String COLUMNS = "id, _key AS `key`, user_id AS userId, url, name, size, created_at AS createdAt";

    /**
     * 按对象 key + 当前用户查照片。
     *
     * <p>同时限定 user_id：即使 key 被他人拿到，也只能删到自己的记录
     * （查不到即 404「图片不存在」，不暴露该 key 是否存在）。
     */
    @Select("SELECT " + COLUMNS + " FROM user.photo WHERE _key = #{key} AND user_id = #{userId}")
    Photo findByKeyAndUser(@Param("key") String key, @Param("userId") Integer userId);

    /**
     * 插入照片记录；主键 id 由数据库自增并回填到 {@link Photo#getId()}。
     * created_at 由 Service 以“上传当天”写入（LocalDate）。
     */
    @Insert("""
            INSERT INTO user.photo (_key, user_id, url, name, size, created_at)
            VALUES (#{key}, #{userId}, #{url}, #{name}, #{size}, #{createdAt})
            """)
    @Options(useGeneratedKeys = true, keyProperty = "id", keyColumn = "id")
    int insert(Photo photo);

    /** 删除指定 key + 用户的一条记录；返回受影响行数（0 视为已被并发删除）。 */
    @Delete("DELETE FROM user.photo WHERE _key = #{key} AND user_id = #{userId}")
    int deleteByKeyAndUser(@Param("key") String key, @Param("userId") Integer userId);

    /**
     * keyset 分页首页：按 id 倒序多查 1 条（LIMIT 21），由 Service 判断 hasMore。
     * 多查一条可避免 count(*) 查询，且新上传图片不会被 offset 分页挤到重复位置。
     */
    @Select("SELECT " + COLUMNS + " FROM user.photo WHERE user_id = #{userId} "
            + "ORDER BY id DESC LIMIT #{limit}")
    List<Photo> findPage(@Param("userId") Integer userId, @Param("limit") int limit);

    /**
     * keyset 分页翻页：{@code id < lastId}，同样多查 1 条。
     * 单独成方法而不写动态 SQL，减少注解里 XML 转义出错的可能。
     */
    @Select("SELECT " + COLUMNS + " FROM user.photo WHERE user_id = #{userId} AND id < #{lastId} "
            + "ORDER BY id DESC LIMIT #{limit}")
    List<Photo> findPageBefore(@Param("userId") Integer userId, @Param("lastId") Integer lastId,
                               @Param("limit") int limit);

    /**
     * 查询“删除前”以该图片 url 作为背景图的当前用户纪念日 id 列表。
     * 必须在删除 photo 行之前调用，否则拿不到引用关系（规范 3.7.3 的 affectedIds）。
     */
    @Select("SELECT id FROM user.anneriversaries WHERE user_id = #{userId} AND bg_image = #{url} ORDER BY id")
    List<Integer> findAnniversaryIdsByBgImage(@Param("userId") Integer userId, @Param("url") String url);

    /**
     * 把指定纪念日的 bg_image 置为空串（规范 3.7.3 推荐方案 B：删除照片时一并清理引用，
     * 避免出现指向已删图片的死链接）。仍限定 user_id，双保险防越权。
     */
    @Update("<script>"
            + "UPDATE user.anneriversaries SET bg_image = '' "
            + "WHERE user_id = #{userId} AND id IN "
            + "<foreach collection='ids' item='id' open='(' separator=',' close=')'>#{id}</foreach>"
            + "</script>")
    int clearBgImageByIds(@Param("userId") Integer userId, @Param("ids") List<Integer> ids);
}