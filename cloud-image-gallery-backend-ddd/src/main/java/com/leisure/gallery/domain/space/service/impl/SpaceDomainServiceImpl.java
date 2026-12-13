package com.leisure.gallery.domain.space.service.impl;

import com.leisure.gallery.domain.space.entity.Space;
import com.leisure.gallery.domain.space.service.SpaceDomainService;
import com.leisure.gallery.domain.space.valueobject.SpaceLevelEnum;
import com.leisure.gallery.domain.user.entity.User;
import com.leisure.gallery.infrastructure.exception.BusinessException;
import com.leisure.gallery.infrastructure.exception.ErrorCode;
import org.springframework.stereotype.Service;

/**
 * 空间领域服务实现
 */
@Service
public class SpaceDomainServiceImpl implements SpaceDomainService {

    @Override
    public void fillSpaceBySpaceLevel(Space space) {
        SpaceLevelEnum spaceLevelEnum = SpaceLevelEnum.getEnumByValue(space.getSpaceLevel());
        if (spaceLevelEnum != null) {
            long maxSize = spaceLevelEnum.getMaxSize();
            if (space.getMaxSize() == null) {
                space.setMaxSize(maxSize);
            }
            long maxCount = spaceLevelEnum.getMaxCount();
            if (space.getMaxCount() == null) {
                space.setMaxCount(maxCount);
            }
        }
    }

    @Override
    public void checkSpaceAuth(User loginUser, Space space) {
        // 仅本人或管理员可编辑
        if (!space.getUserId().equals(loginUser.getId()) && !loginUser.isAdmin()) {
            throw new BusinessException(ErrorCode.NO_AUTH_ERROR);
        }
    }
}
