package com.leisure.gallery.domain.space.service;

import com.leisure.gallery.domain.space.entity.Space;
import com.leisure.gallery.domain.user.entity.User;

/**
 * 空间领域服务
 */
public interface SpaceDomainService {

    /**
     * 根据空间级别填充空间对象
     */
    void fillSpaceBySpaceLevel(Space space);

    /**
     * 校验空间权限
     */
    void checkSpaceAuth(User loginUser, Space space);
}
