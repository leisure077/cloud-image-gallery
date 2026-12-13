package com.leisure.gallery.domain.user.repository;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.leisure.gallery.domain.user.entity.User;
import com.leisure.gallery.domain.user.valueobject.UserQuery;

import java.util.Collection;
import java.util.List;

/**
 * 用户仓储（领域视角）
 */
public interface UserRepository {

    User getById(long id);

    boolean save(User user);

    boolean updateById(User user);

    boolean removeById(long id);

    /**
     * 统计指定账号的用户数量
     */
    long countByAccount(String userAccount);

    /**
     * 按账号查询用户
     */
    User getByAccount(String userAccount);

    Page<User> page(Page<User> page, UserQuery query);

    List<User> listByIds(Collection<Long> ids);
}
