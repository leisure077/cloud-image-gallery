package com.leisure.gallery.application.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.leisure.gallery.domain.user.entity.User;
import com.leisure.gallery.infrastructure.common.DeleteRequest;
import com.leisure.gallery.interfaces.dto.user.UserLoginRequest;
import com.leisure.gallery.interfaces.dto.user.UserQueryRequest;
import com.leisure.gallery.interfaces.dto.user.UserRegisterRequest;
import com.leisure.gallery.interfaces.vo.user.LoginUserVO;
import com.leisure.gallery.interfaces.vo.user.UserVO;

import javax.servlet.http.HttpServletRequest;
import java.util.Collection;
import java.util.List;

/**
 * 用户应用服务
 */
public interface UserApplicationService {

    long userRegister(UserRegisterRequest userRegisterRequest);

    LoginUserVO userLogin(UserLoginRequest userLoginRequest, HttpServletRequest request);

    String getEncryptPassword(String userPassword);

    User getLoginUser(HttpServletRequest request);

    LoginUserVO getLoginUserVO(User user);

    UserVO getUserVO(User user);

    List<UserVO> getUserVOList(List<User> userList);

    boolean userLogout(HttpServletRequest request);

    boolean exchangeVip(User user, String vipCode);

    User getUserById(long id);

    UserVO getUserVOById(long id);

    boolean deleteUser(DeleteRequest deleteRequest);

    void updateUser(User user);

    Page<UserVO> listUserVOByPage(UserQueryRequest userQueryRequest);

    List<User> listByIds(Collection<Long> ids);

    long saveUser(User userEntity);
}
