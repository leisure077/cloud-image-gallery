package com.leisure.gallery.infrastructure.repository;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.leisure.gallery.domain.space.entity.Space;
import com.leisure.gallery.domain.space.repository.SpaceRepository;
import com.leisure.gallery.infrastructure.mapper.SpaceMapper;
import org.springframework.stereotype.Service;

/**
 * 空间仓储实现
 */
@Service
public class SpaceRepositoryImpl extends ServiceImpl<SpaceMapper, Space> implements SpaceRepository {

    @Override
    public boolean updateQuota(long spaceId, long deltaSize, long deltaCount) {
        return this.lambdaUpdate()
                .eq(Space::getId, spaceId)
                .setSql("totalSize = totalSize + " + deltaSize)
                .setSql("totalCount = totalCount + " + deltaCount)
                .update();
    }
}
