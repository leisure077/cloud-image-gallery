package com.leisure.gallery.domain.user.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.leisure.gallery.domain.user.entity.User;
import com.leisure.gallery.domain.user.valueobject.UserQuery;

import javax.servlet.http.HttpServletRequest;
import java.util.Collection;
import java.util.List;

/**
 * 用户领域服务
 */
public interface UserDomainService {

    /**
     * 用户注册
     *
     * @return 新用户 id
     */
    long userRegister(String userAccount, String userPassword, String checkPassword);

    /**
     * 用户登录
     *
     * @return 登录用户领域对象
     */
    User userLogin(String userAccount, String userPassword, HttpServletRequest request);

    /**
     * 获取加密后的密码
     */
    String getEncryptPassword(String userPassword);

    /**
     * 兑换会员：校验兑换码并标记已使用，更新用户会员信息（角色、过期时间、兑换码）
     */
    boolean exchangeVip(User user, String vipCode);

    /**
     * 获取当前登录用户
     */
    User getLoginUser(HttpServletRequest request);

    /**
     * 用户注销
     */
    boolean userLogout(HttpServletRequest request);

    /**
     * 分页查询用户
     */
    Page<User> page(Page<User> userPage, UserQuery query);

    User getById(long id);

    List<User> listByIds(Collection<Long> ids);

    boolean saveUser(User user);

    boolean removeById(Long id);

    boolean updateById(User user);
}
