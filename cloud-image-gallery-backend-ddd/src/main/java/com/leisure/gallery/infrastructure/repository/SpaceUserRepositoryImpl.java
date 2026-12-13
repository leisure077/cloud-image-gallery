package com.leisure.gallery.infrastructure.repository;

import cn.hutool.core.bean.BeanUtil;
import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.util.ObjUtil;
import cn.hutool.core.util.StrUtil;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.leisure.gallery.domain.space.entity.SpaceUser;
import com.leisure.gallery.domain.space.repository.SpaceUserRepository;
import com.leisure.gallery.domain.space.valueobject.SpaceUserQuery;
import com.leisure.gallery.infrastructure.mapper.SpaceUserMapper;
import com.leisure.gallery.infrastructure.persistence.dataobject.SpaceUserDO;
import org.springframework.stereotype.Repository;

import javax.annotation.Resource;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

/**
 * 空间用户仓储实现
 */
@Repository
public class SpaceUserRepositoryImpl implements SpaceUserRepository {

    @Resource
    private SpaceUserMapper spaceUserMapper;

    @Override
    public SpaceUser getById(long id) {
        return toEntity(spaceUserMapper.selectById(id));
    }

    @Override
    public boolean save(SpaceUser spaceUser) {
        SpaceUserDO spaceUserDO = toDO(spaceUser);
        boolean result = spaceUserMapper.insert(spaceUserDO) > 0;
        spaceUser.setId(spaceUserDO.getId());
        return result;
    }

    @Override
    public boolean updateById(SpaceUser spaceUser) {
        return spaceUserMapper.updateById(toDO(spaceUser)) > 0;
    }

    @Override
    public boolean removeById(long id) {
        return spaceUserMapper.deleteById(id) > 0;
    }

    @Override
    public SpaceUser getBySpaceIdAndUserId(Long spaceId, Long userId) {
        QueryWrapper<SpaceUserDO> queryWrapper = new QueryWrapper<>();
        queryWrapper.eq("spaceId", spaceId).eq("userId", userId);
        return toEntity(spaceUserMapper.selectOne(queryWrapper));
    }

    @Override
    public SpaceUser getOne(SpaceUserQuery query) {
        return toEntity(spaceUserMapper.selectOne(buildQueryWrapper(query)));
    }

    @Override
    public List<SpaceUser> list(SpaceUserQuery query) {
        return toEntityList(spaceUserMapper.selectList(buildQueryWrapper(query)));
    }

    private QueryWrapper<SpaceUserDO> buildQueryWrapper(SpaceUserQuery query) {
        QueryWrapper<SpaceUserDO> queryWrapper = new QueryWrapper<>();
        if (query == null) {
            return queryWrapper;
        }
        queryWrapper.eq(ObjUtil.isNotEmpty(query.getId()), "id", query.getId());
        queryWrapper.eq(ObjUtil.isNotEmpty(query.getSpaceId()), "spaceId", query.getSpaceId());
        queryWrapper.eq(ObjUtil.isNotEmpty(query.getUserId()), "userId", query.getUserId());
        queryWrapper.eq(StrUtil.isNotBlank(query.getSpaceRole()), "spaceRole", query.getSpaceRole());
        return queryWrapper;
    }

    private SpaceUser toEntity(SpaceUserDO spaceUserDO) {
        if (spaceUserDO == null) {
            return null;
        }
        SpaceUser spaceUser = new SpaceUser();
        BeanUtil.copyProperties(spaceUserDO, spaceUser);
        return spaceUser;
    }

    private List<SpaceUser> toEntityList(List<SpaceUserDO> spaceUserDOList) {
        if (CollUtil.isEmpty(spaceUserDOList)) {
            return new ArrayList<>();
        }
        return spaceUserDOList.stream().map(this::toEntity).collect(Collectors.toList());
    }

    private SpaceUserDO toDO(SpaceUser spaceUser) {
        if (spaceUser == null) {
            return null;
        }
        SpaceUserDO spaceUserDO = new SpaceUserDO();
        BeanUtil.copyProperties(spaceUser, spaceUserDO);
        return spaceUserDO;
    }
}
