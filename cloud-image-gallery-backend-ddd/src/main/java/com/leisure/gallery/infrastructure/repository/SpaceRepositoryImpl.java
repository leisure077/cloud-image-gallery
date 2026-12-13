package com.leisure.gallery.infrastructure.repository;

import cn.hutool.core.bean.BeanUtil;
import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.util.ObjUtil;
import cn.hutool.core.util.StrUtil;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.UpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.leisure.gallery.domain.space.entity.Space;
import com.leisure.gallery.domain.space.repository.SpaceRepository;
import com.leisure.gallery.domain.space.valueobject.SpaceQuery;
import com.leisure.gallery.infrastructure.mapper.SpaceMapper;
import com.leisure.gallery.infrastructure.persistence.dataobject.SpaceDO;
import com.leisure.gallery.shared.utils.SqlSortUtils;
import org.springframework.stereotype.Repository;

import javax.annotation.Resource;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.stream.Collectors;

/**
 * 空间仓储实现
 */
@Repository
public class SpaceRepositoryImpl implements SpaceRepository {

    @Resource
    private SpaceMapper spaceMapper;

    @Override
    public Space getById(long id) {
        return toEntity(spaceMapper.selectById(id));
    }

    @Override
    public boolean save(Space space) {
        SpaceDO spaceDO = toDO(space);
        boolean result = spaceMapper.insert(spaceDO) > 0;
        space.setId(spaceDO.getId());
        return result;
    }

    @Override
    public boolean updateById(Space space) {
        return spaceMapper.updateById(toDO(space)) > 0;
    }

    @Override
    public boolean removeById(long id) {
        return spaceMapper.deleteById(id) > 0;
    }

    @Override
    public boolean updateQuota(long spaceId, long deltaSize, long deltaCount) {
        UpdateWrapper<SpaceDO> updateWrapper = new UpdateWrapper<>();
        updateWrapper.eq("id", spaceId)
                .setSql("totalSize = totalSize + " + deltaSize)
                .setSql("totalCount = totalCount + " + deltaCount);
        return spaceMapper.update(null, updateWrapper) > 0;
    }

    @Override
    public boolean existsByUserIdAndType(Long userId, Integer spaceType) {
        QueryWrapper<SpaceDO> queryWrapper = new QueryWrapper<>();
        queryWrapper.eq("userId", userId).eq("spaceType", spaceType);
        return spaceMapper.selectCount(queryWrapper) > 0;
    }

    @Override
    public Page<Space> page(Page<Space> page, SpaceQuery query) {
        Page<SpaceDO> doPage = new Page<>(page.getCurrent(), page.getSize(), page.getTotal());
        spaceMapper.selectPage(doPage, buildQueryWrapper(query));
        Page<Space> result = new Page<>(doPage.getCurrent(), doPage.getSize(), doPage.getTotal());
        result.setRecords(toEntityList(doPage.getRecords()));
        return result;
    }

    @Override
    public List<Space> listByIds(Collection<Long> ids) {
        if (CollUtil.isEmpty(ids)) {
            return new ArrayList<>();
        }
        return toEntityList(spaceMapper.selectByIds(ids));
    }

    @Override
    public List<Space> listTopByTotalSize(int topN) {
        int limit = Math.max(1, Math.min(topN, 100));
        QueryWrapper<SpaceDO> queryWrapper = new QueryWrapper<>();
        queryWrapper.select("id", "spaceName", "userId", "totalSize")
                .orderByDesc("totalSize")
                .last("limit " + limit);
        return toEntityList(spaceMapper.selectList(queryWrapper));
    }

    private QueryWrapper<SpaceDO> buildQueryWrapper(SpaceQuery query) {
        QueryWrapper<SpaceDO> queryWrapper = new QueryWrapper<>();
        if (query == null) {
            return queryWrapper;
        }
        queryWrapper.eq(ObjUtil.isNotEmpty(query.getId()), "id", query.getId());
        queryWrapper.eq(ObjUtil.isNotEmpty(query.getUserId()), "userId", query.getUserId());
        queryWrapper.like(StrUtil.isNotBlank(query.getSpaceName()), "spaceName", query.getSpaceName());
        queryWrapper.eq(ObjUtil.isNotEmpty(query.getSpaceLevel()), "spaceLevel", query.getSpaceLevel());
        queryWrapper.eq(ObjUtil.isNotEmpty(query.getSpaceType()), "spaceType", query.getSpaceType());
        // 排序（仅允许白名单字段，防止 SQL 注入）
        String safeSortField = SqlSortUtils.validateSortField(query.getSortField(), SqlSortUtils.SPACE_SORT_FIELDS);
        queryWrapper.orderBy(safeSortField != null, SqlSortUtils.isAscend(query.getSortOrder()), safeSortField);
        return queryWrapper;
    }

    private Space toEntity(SpaceDO spaceDO) {
        if (spaceDO == null) {
            return null;
        }
        Space space = new Space();
        BeanUtil.copyProperties(spaceDO, space);
        return space;
    }

    private List<Space> toEntityList(List<SpaceDO> spaceDOList) {
        if (CollUtil.isEmpty(spaceDOList)) {
            return new ArrayList<>();
        }
        return spaceDOList.stream().map(this::toEntity).collect(Collectors.toList());
    }

    private SpaceDO toDO(Space space) {
        if (space == null) {
            return null;
        }
        SpaceDO spaceDO = new SpaceDO();
        BeanUtil.copyProperties(space, spaceDO);
        return spaceDO;
    }
}
