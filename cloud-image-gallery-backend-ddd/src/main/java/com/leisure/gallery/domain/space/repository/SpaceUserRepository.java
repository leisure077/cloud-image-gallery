package com.leisure.gallery.domain.space.repository;

import com.leisure.gallery.domain.space.entity.SpaceUser;
import com.leisure.gallery.domain.space.valueobject.SpaceUserQuery;

import java.util.List;

/**
 * 空间用户仓储（领域视角）
 */
public interface SpaceUserRepository {

    SpaceUser getById(long id);

    boolean save(SpaceUser spaceUser);

    boolean updateById(SpaceUser spaceUser);

    boolean removeById(long id);

    /**
     * 查询用户在指定空间中的成员记录
     */
    SpaceUser getBySpaceIdAndUserId(Long spaceId, Long userId);

    SpaceUser getOne(SpaceUserQuery query);

    List<SpaceUser> list(SpaceUserQuery query);
}
