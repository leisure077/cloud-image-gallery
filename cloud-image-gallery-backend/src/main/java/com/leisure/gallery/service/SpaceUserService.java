package com.leisure.gallery.service;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.leisure.gallery.model.dto.space.SpaceAddRequest;
import com.leisure.gallery.model.dto.space.SpaceQueryRequest;
import com.leisure.gallery.model.dto.spaceuser.SpaceUserAddRequest;
import com.leisure.gallery.model.dto.spaceuser.SpaceUserEditRequest;
import com.leisure.gallery.model.dto.spaceuser.SpaceUserQueryRequest;
import com.leisure.gallery.model.entity.Space;
import com.leisure.gallery.model.entity.SpaceUser;
import com.baomidou.mybatisplus.extension.service.IService;
import com.leisure.gallery.model.entity.User;
import com.leisure.gallery.model.vo.SpaceUserVO;
import com.leisure.gallery.model.vo.SpaceVO;

import javax.servlet.http.HttpServletRequest;
import java.util.List;

/**
 * @author leisure
 * @description 针对表【space_user(空间用户关联)】的数据库操作Service
 * @createDate 2025-01-02 20:07:15
 */
public interface SpaceUserService extends IService<SpaceUser> {

    /**
     * 创建空间成员
     *
     * @param spaceUserAddRequest
     * @return
     */
    long addSpaceUser(SpaceUserAddRequest spaceUserAddRequest);

    /**
     * 移除空间成员（含所有者保护与最后管理员保护）
     *
     * @param id 空间成员记录 id
     * @return 被移除的成员记录，便于上层失效权限缓存
     */
    SpaceUser removeSpaceUser(long id);

    /**
     * 编辑空间成员角色（含所有者保护与最后管理员保护）
     *
     * @param spaceUserEditRequest 编辑请求
     * @return 更新后的成员记录
     */
    SpaceUser editSpaceUser(SpaceUserEditRequest spaceUserEditRequest);

    /**
     * 退出空间（空间所有者不能退出，只能转让或删除空间）
     *
     * @param spaceId   空间 id
     * @param loginUser 登录用户
     */
    void exitSpace(long spaceId, User loginUser);

    /**
     * 校验空间成员
     *
     * @param spaceUser
     * @param add       是否为创建时检验
     */
    void validSpaceUser(SpaceUser spaceUser, boolean add);

    /**
     * 获取空间成员包装类（单条）
     *
     * @param spaceUser
     * @param request
     * @return
     */
    SpaceUserVO getSpaceUserVO(SpaceUser spaceUser, HttpServletRequest request);

    /**
     * 获取空间成员包装类（列表）
     *
     * @param spaceUserList
     * @return
     */
    List<SpaceUserVO> getSpaceUserVOList(List<SpaceUser> spaceUserList);

    /**
     * 获取查询对象
     *
     * @param spaceUserQueryRequest
     * @return
     */
    QueryWrapper<SpaceUser> getQueryWrapper(SpaceUserQueryRequest spaceUserQueryRequest);
}
