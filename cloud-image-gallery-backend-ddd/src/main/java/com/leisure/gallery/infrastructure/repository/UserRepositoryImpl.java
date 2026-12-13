package com.leisure.gallery.infrastructure.repository;

import cn.hutool.core.bean.BeanUtil;
import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.util.ObjUtil;
import cn.hutool.core.util.StrUtil;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.leisure.gallery.domain.user.entity.User;
import com.leisure.gallery.domain.user.repository.UserRepository;
import com.leisure.gallery.domain.user.valueobject.UserQuery;
import com.leisure.gallery.infrastructure.mapper.UserMapper;
import com.leisure.gallery.infrastructure.persistence.dataobject.UserDO;
import com.leisure.gallery.shared.utils.SqlSortUtils;
import org.springframework.stereotype.Repository;

import javax.annotation.Resource;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.stream.Collectors;

/**
 * 用户仓储实现
 */
@Repository
public class UserRepositoryImpl implements UserRepository {

    @Resource
    private UserMapper userMapper;

    @Override
    public User getById(long id) {
        return toEntity(userMapper.selectById(id));
    }

    @Override
    public boolean save(User user) {
        UserDO userDO = toDO(user);
        boolean result = userMapper.insert(userDO) > 0;
        user.setId(userDO.getId());
        return result;
    }

    @Override
    public boolean updateById(User user) {
        return userMapper.updateById(toDO(user)) > 0;
    }

    @Override
    public boolean removeById(long id) {
        return userMapper.deleteById(id) > 0;
    }

    @Override
    public long countByAccount(String userAccount) {
        QueryWrapper<UserDO> queryWrapper = new QueryWrapper<>();
        queryWrapper.eq("userAccount", userAccount);
        return userMapper.selectCount(queryWrapper);
    }

    @Override
    public User getByAccount(String userAccount) {
        QueryWrapper<UserDO> queryWrapper = new QueryWrapper<>();
        queryWrapper.eq("userAccount", userAccount);
        return toEntity(userMapper.selectOne(queryWrapper));
    }

    @Override
    public Page<User> page(Page<User> page, UserQuery query) {
        Page<UserDO> doPage = new Page<>(page.getCurrent(), page.getSize(), page.getTotal());
        userMapper.selectPage(doPage, buildQueryWrapper(query));
        Page<User> result = new Page<>(doPage.getCurrent(), doPage.getSize(), doPage.getTotal());
        result.setRecords(toEntityList(doPage.getRecords()));
        return result;
    }

    @Override
    public List<User> listByIds(Collection<Long> ids) {
        if (CollUtil.isEmpty(ids)) {
            return new ArrayList<>();
        }
        return toEntityList(userMapper.selectByIds(ids));
    }

    private QueryWrapper<UserDO> buildQueryWrapper(UserQuery query) {
        QueryWrapper<UserDO> queryWrapper = new QueryWrapper<>();
        if (query == null) {
            return queryWrapper;
        }
        queryWrapper.eq(ObjUtil.isNotNull(query.getId()), "id", query.getId());
        queryWrapper.eq(StrUtil.isNotBlank(query.getUserRole()), "userRole", query.getUserRole());
        queryWrapper.like(StrUtil.isNotBlank(query.getUserAccount()), "userAccount", query.getUserAccount());
        queryWrapper.like(StrUtil.isNotBlank(query.getUserName()), "userName", query.getUserName());
        queryWrapper.like(StrUtil.isNotBlank(query.getUserProfile()), "userProfile", query.getUserProfile());
        // 排序（仅允许白名单字段，防止 SQL 注入）
        String safeSortField = SqlSortUtils.validateSortField(query.getSortField(), SqlSortUtils.USER_SORT_FIELDS);
        queryWrapper.orderBy(safeSortField != null, SqlSortUtils.isAscend(query.getSortOrder()), safeSortField);
        return queryWrapper;
    }

    private User toEntity(UserDO userDO) {
        if (userDO == null) {
            return null;
        }
        User user = new User();
        BeanUtil.copyProperties(userDO, user);
        return user;
    }

    private List<User> toEntityList(List<UserDO> userDOList) {
        if (CollUtil.isEmpty(userDOList)) {
            return new ArrayList<>();
        }
        return userDOList.stream().map(this::toEntity).collect(Collectors.toList());
    }

    private UserDO toDO(User user) {
        if (user == null) {
            return null;
        }
        UserDO userDO = new UserDO();
        BeanUtil.copyProperties(user, userDO);
        return userDO;
    }
}
