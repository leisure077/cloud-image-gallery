package com.leisure.gallery.domain.space.repository;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.leisure.gallery.domain.space.entity.Space;
import com.leisure.gallery.domain.space.valueobject.SpaceQuery;

import java.util.Collection;
import java.util.List;

/**
 * 空间仓储（领域视角）
 */
public interface SpaceRepository {

    Space getById(long id);

    boolean save(Space space);

    boolean updateById(Space space);

    boolean removeById(long id);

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

    /**
     * 判断用户是否已创建指定类型的空间
     */
    boolean existsByUserIdAndType(Long userId, Integer spaceType);

    Page<Space> page(Page<Space> page, SpaceQuery query);

    List<Space> listByIds(Collection<Long> ids);

    /**
     * 按使用体积倒序取前 N 个空间
     */
    List<Space> listTopByTotalSize(int topN);
}
