package com.wei.service;

import com.wei.dto.CreateAnniversaryRequest;
import com.wei.dto.UpdateAnniversaryRequest;
import com.wei.pojo.Anniversaries;

import java.util.List;

/**
 * 纪念日业务接口（docs/接口规范.md 3.4）。
 *
 * <p>归属一律取 {@code UserContext.requireUserId()}，方法参数中没有 userId，
 * 从签名层面杜绝「客户端传 userId 冒充他人」的越权可能。
 */
public interface AnniversariesService {

    /** 当前用户全部纪念日，date 升序、同日 id 升序；无数据返回空数组而非 null。 */
    List<Anniversaries> list();

    /** 当前用户的单条纪念日；不存在或不属于当前用户抛 404「纪念日不存在」。 */
    Anniversaries getById(Integer id);

    /** 新建并返回服务端生成的完整对象（201）。 */
    Anniversaries create(CreateAnniversaryRequest request);

    /** 部分更新并返回最新完整对象；不存在或不属于当前用户抛 404「纪念日不存在」。 */
    Anniversaries update(Integer id, UpdateAnniversaryRequest request);

    /** 删除；不存在或不属于当前用户抛 404「纪念日不存在」。 */
    void delete(Integer id);
}