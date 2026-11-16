package com.leisure.gallery.controller;

import cn.hutool.core.util.ObjectUtil;
import com.leisure.gallery.common.BaseResponse;
import com.leisure.gallery.common.DeleteRequest;
import com.leisure.gallery.common.ResultUtils;
import com.leisure.gallery.exception.BusinessException;
import com.leisure.gallery.exception.ErrorCode;
import com.leisure.gallery.exception.ThrowUtils;
import com.leisure.gallery.manager.auth.SpaceUserAuthManager;
import com.leisure.gallery.manager.auth.annotation.SaSpaceCheckPermission;
import com.leisure.gallery.manager.auth.model.SpaceResourceType;
import com.leisure.gallery.manager.auth.model.SpaceUserPermissionConstant;
import com.leisure.gallery.model.dto.spaceuser.SpaceUserAddRequest;
import com.leisure.gallery.model.dto.spaceuser.SpaceUserEditRequest;
import com.leisure.gallery.model.dto.spaceuser.SpaceUserQueryRequest;
import com.leisure.gallery.model.entity.SpaceUser;
import com.leisure.gallery.model.entity.User;
import com.leisure.gallery.model.enums.SpaceTypeEnum;
import com.leisure.gallery.model.vo.SpaceUserVO;
import com.leisure.gallery.service.SpaceUserService;
import com.leisure.gallery.service.UserService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import javax.annotation.Resource;
import javax.servlet.http.HttpServletRequest;
import java.util.List;
import java.util.stream.Collectors;

/**
 * 空间成员管理
 */
@RestController
@RequestMapping("/spaceUser")
@Slf4j
public class SpaceUserController {

    @Resource
    private SpaceUserService spaceUserService;

    @Resource
    private UserService userService;

    @Resource
    private SpaceUserAuthManager spaceUserAuthManager;

    /**
     * 添加成员到空间
     */
    @PostMapping("/add")
    @SaSpaceCheckPermission(value = SpaceUserPermissionConstant.SPACE_USER_MANAGE,
            resource = SpaceResourceType.SPACE, resourceIdParam = "spaceId")
    public BaseResponse<Long> addSpaceUser(@RequestBody SpaceUserAddRequest spaceUserAddRequest, HttpServletRequest request) {
        ThrowUtils.throwIf(spaceUserAddRequest == null, ErrorCode.PARAMS_ERROR);
        long id = spaceUserService.addSpaceUser(spaceUserAddRequest);
        spaceUserAuthManager.evictPermission(spaceUserAddRequest.getSpaceId(), spaceUserAddRequest.getUserId());
        return ResultUtils.success(id);
    }

    /**
     * 从空间移除成员
     */
    @PostMapping("/delete")
    @SaSpaceCheckPermission(value = SpaceUserPermissionConstant.SPACE_USER_MANAGE,
            resource = SpaceResourceType.SPACE_USER, resourceIdParam = "id")
    public BaseResponse<Boolean> deleteSpaceUser(@RequestBody DeleteRequest deleteRequest,
                                                 HttpServletRequest request) {
        if (deleteRequest == null || deleteRequest.getId() <= 0) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR);
        }
        SpaceUser spaceUser = spaceUserService.removeSpaceUser(deleteRequest.getId());
        spaceUserAuthManager.evictPermission(spaceUser.getSpaceId(), spaceUser.getUserId());
        return ResultUtils.success(true);
    }

    /**
     * 查询某个成员在某个空间的信息
     */
    @PostMapping("/get")
    @SaSpaceCheckPermission(value = SpaceUserPermissionConstant.SPACE_USER_MANAGE,
            resource = SpaceResourceType.SPACE, resourceIdParam = "spaceId")
    public BaseResponse<SpaceUser> getSpaceUser(@RequestBody SpaceUserQueryRequest spaceUserQueryRequest) {
        // 参数校验
        ThrowUtils.throwIf(spaceUserQueryRequest == null, ErrorCode.PARAMS_ERROR);
        Long spaceId = spaceUserQueryRequest.getSpaceId();
        Long userId = spaceUserQueryRequest.getUserId();
        ThrowUtils.throwIf(ObjectUtil.hasEmpty(spaceId, userId), ErrorCode.PARAMS_ERROR);
        // 查询数据库
        SpaceUser spaceUser = spaceUserService.getOne(spaceUserService.getQueryWrapper(spaceUserQueryRequest));
        ThrowUtils.throwIf(spaceUser == null, ErrorCode.NOT_FOUND_ERROR);
        return ResultUtils.success(spaceUser);
    }

    /**
     * 查询成员信息列表
     */
    @PostMapping("/list")
    @SaSpaceCheckPermission(value = SpaceUserPermissionConstant.SPACE_USER_MANAGE,
            resource = SpaceResourceType.SPACE, resourceIdParam = "spaceId")
    public BaseResponse<List<SpaceUserVO>> listSpaceUser(@RequestBody SpaceUserQueryRequest spaceUserQueryRequest,
                                                         HttpServletRequest request) {
        ThrowUtils.throwIf(spaceUserQueryRequest == null, ErrorCode.PARAMS_ERROR);
        List<SpaceUser> spaceUserList = spaceUserService.list(
                spaceUserService.getQueryWrapper(spaceUserQueryRequest)
        );
        return ResultUtils.success(spaceUserService.getSpaceUserVOList(spaceUserList));
    }

    /**
     * 编辑成员信息（设置权限）
     */
    @PostMapping("/edit")
    @SaSpaceCheckPermission(value = SpaceUserPermissionConstant.SPACE_USER_MANAGE,
            resource = SpaceResourceType.SPACE_USER, resourceIdParam = "id")
    public BaseResponse<Boolean> editSpaceUser(@RequestBody SpaceUserEditRequest spaceUserEditRequest,
                                               HttpServletRequest request) {
        if (spaceUserEditRequest == null || spaceUserEditRequest.getId() == null
                || spaceUserEditRequest.getId() <= 0) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR);
        }
        SpaceUser spaceUser = spaceUserService.editSpaceUser(spaceUserEditRequest);
        spaceUserAuthManager.evictPermission(spaceUser.getSpaceId(), spaceUser.getUserId());
        return ResultUtils.success(true);
    }

    /**
     * 退出空间（空间所有者不能退出）
     */
    @PostMapping("/exit")
    public BaseResponse<Boolean> exitSpace(@RequestBody SpaceUserQueryRequest spaceUserQueryRequest,
                                           HttpServletRequest request) {
        ThrowUtils.throwIf(spaceUserQueryRequest == null || spaceUserQueryRequest.getSpaceId() == null,
                ErrorCode.PARAMS_ERROR);
        User loginUser = userService.getLoginUser(request);
        Long spaceId = spaceUserQueryRequest.getSpaceId();
        spaceUserService.exitSpace(spaceId, loginUser);
        spaceUserAuthManager.evictPermission(spaceId, loginUser.getId());
        return ResultUtils.success(true);
    }

    /**
     * 查询我加入的团队空间列表
     */
    @PostMapping("/list/my")
    public BaseResponse<List<SpaceUserVO>> listMyTeamSpace(HttpServletRequest request) {
        User loginUser = userService.getLoginUser(request);
        SpaceUserQueryRequest spaceUserQueryRequest = new SpaceUserQueryRequest();
        spaceUserQueryRequest.setUserId(loginUser.getId());
        List<SpaceUser> spaceUserList = spaceUserService.list(
                spaceUserService.getQueryWrapper(spaceUserQueryRequest)
        );
        // 只返回团队空间，私有空间不计入“我的团队”
        List<SpaceUserVO> teamSpaceList = spaceUserService.getSpaceUserVOList(spaceUserList).stream()
                .filter(spaceUserVO -> spaceUserVO.getSpace() != null
                        && spaceUserVO.getSpace().getSpaceType() != null
                        && SpaceTypeEnum.TEAM.getValue() == spaceUserVO.getSpace().getSpaceType())
                .collect(Collectors.toList());
        return ResultUtils.success(teamSpaceList);
    }
}