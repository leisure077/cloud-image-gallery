package com.leisure.gallery.domain.space.repository;

import com.baomidou.mybatisplus.extension.service.IService;
import com.leisure.gallery.domain.space.entity.Space;

/**
 * 空间仓储
 */
public interface SpaceRepository extends IService<Space> {

    /**
     * 更新空间使用额度（占用/释放总量与总条数）
     * <p>
     * 使用数据库原子自增/自减，避免读改写的并发覆盖问题
     *
     * @param spaceId    空间 id
     * @param deltaSize  体积变化量（正数占用，负数释放）
     * @param deltaCount 条数变化量（正数占用，负数释放）
     * @return 是否更新成功
     */
    boolean updateQuota(long spaceId, long deltaSize, long deltaCount);
}
