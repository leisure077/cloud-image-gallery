package com.leisure.gallery.manager.auth;

import cn.hutool.core.util.StrUtil;
import cn.hutool.extra.servlet.ServletUtil;
import cn.hutool.http.ContentType;
import cn.hutool.json.JSONUtil;
import cn.dev33.satoken.stp.StpInterface;
import com.leisure.gallery.exception.BusinessException;
import com.leisure.gallery.exception.ErrorCode;
import com.leisure.gallery.manager.auth.annotation.SaSpaceCheckPermission;
import com.leisure.gallery.manager.auth.model.SpaceResourceType;
import com.leisure.gallery.manager.auth.model.SpaceUserPermissionConstant;
import com.leisure.gallery.model.entity.Picture;
import com.leisure.gallery.model.entity.Space;
import com.leisure.gallery.model.entity.SpaceUser;
import com.leisure.gallery.model.entity.User;
import com.leisure.gallery.model.enums.SpaceRoleEnum;
import com.leisure.gallery.service.PictureService;
import com.leisure.gallery.service.SpaceService;
import com.leisure.gallery.service.SpaceUserService;
import com.leisure.gallery.service.UserService;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerMapping;

import javax.annotation.Resource;
import javax.servlet.http.HttpServletRequest;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import static com.leisure.gallery.constant.UserConstant.USER_LOGIN_STATE;

/**
 * 自定义权限加载接口实现类
 * <p>
 * 空间鉴权只按 {@link SaSpaceCheckPermission#resource()} 声明的资源类型解析资源 id，
 * 避免一次请求中同时读取 spaceId、pictureId 等多个字段导致校验对象与实际操作对象不一致。
 */
@Component
public class StpInterfaceImpl implements StpInterface {

    @Resource
    private UserService userService;

    @Resource
    private SpaceService spaceService;

    @Resource
    private SpaceUserService spaceUserService;

    @Resource
    private PictureService pictureService;

    @Resource
    private SpaceUserAuthManager spaceUserAuthManager;

    /**
     * 返回一个账号所拥有的权限码集合
     */
    @Override
    public List<String> getPermissionList(Object loginId, String loginType) {
        // 判断 loginType，仅对类型为 "space" 进行权限校验
        if (!StpKit.SPACE_TYPE.equals(loginType)) {
            return new ArrayList<>();
        }
        User loginUser = getLoginUser(loginId);
        if (loginUser == null) {
            throw new BusinessException(ErrorCode.NO_AUTH_ERROR, "用户未登录");
        }
        SpaceAuthResource resource = resolveResource();
        switch (resource.getType()) {
            case SPACE:
                return getSpacePermissionList(resource, loginUser);
            case PICTURE:
                return getPicturePermissionList(resource, loginUser);
            case SPACE_USER:
                return getSpaceUserPermissionList(resource, loginUser);
            case NONE:
            default:
                // 未声明具体资源，按公共图库权限处理（默认最小权限）
                return spaceUserAuthManager.getPublicPermissionList(loginUser);
        }
    }

    /**
     * 本项目中不使用。返回一个账号所拥有的角色标识集合 (权限与角色可分开校验)
     */
    @Override
    public List<String> getRoleList(Object loginId, String loginType) {
        return new ArrayList<>();
    }

    /**
     * 从 Space 会话中获取登录用户
     */
    private User getLoginUser(Object loginId) {
        try {
            Object user = StpKit.SPACE.getSessionByLoginId(loginId).get(USER_LOGIN_STATE);
            return (User) user;
        } catch (Exception e) {
            return null;
        }
    }

    /**
     * 空间资源：按 spaceId 校验
     */
    private List<String> getSpacePermissionList(SpaceAuthResource resource, User loginUser) {
        Long spaceId = resource.getId();
        if (spaceId == null) {
            return resource.isRequired()
                    ? new ArrayList<>()
                    : spaceUserAuthManager.getPublicPermissionList(loginUser);
        }
        Space space = spaceService.getById(spaceId);
        if (space == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND_ERROR, "未找到空间信息");
        }
        return spaceUserAuthManager.getPermissionList(space, loginUser);
    }

    /**
     * 图片资源：根据图片所属空间校验；公共图库图片仅本人或平台管理员拥有全部权限
     */
    private List<String> getPicturePermissionList(SpaceAuthResource resource, User loginUser) {
        Long pictureId = resource.getId();
        if (pictureId == null) {
            return resource.isRequired()
                    ? new ArrayList<>()
                    : spaceUserAuthManager.getPublicPermissionList(loginUser);
        }
        Picture picture = pictureService.lambdaQuery()
                .eq(Picture::getId, pictureId)
                .select(Picture::getId, Picture::getSpaceId, Picture::getUserId)
                .one();
        if (picture == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND_ERROR, "未找到图片信息");
        }
        Long spaceId = picture.getSpaceId();
        // 公共图库
        if (spaceId == null) {
            if (picture.getUserId().equals(loginUser.getId()) || userService.isAdmin(loginUser)) {
                return spaceUserAuthManager.getPermissionsByRole(SpaceRoleEnum.ADMIN.getValue());
            }
            return Collections.singletonList(SpaceUserPermissionConstant.PICTURE_VIEW);
        }
        Space space = spaceService.getById(spaceId);
        if (space == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND_ERROR, "未找到空间信息");
        }
        return spaceUserAuthManager.getPermissionList(space, loginUser);
    }

    /**
     * 空间成员资源：先查成员所属空间，再按空间校验
     */
    private List<String> getSpaceUserPermissionList(SpaceAuthResource resource, User loginUser) {
        Long spaceUserId = resource.getId();
        if (spaceUserId == null) {
            return resource.isRequired()
                    ? new ArrayList<>()
                    : spaceUserAuthManager.getPublicPermissionList(loginUser);
        }
        SpaceUser spaceUser = spaceUserService.getById(spaceUserId);
        if (spaceUser == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND_ERROR, "未找到空间成员信息");
        }
        Space space = spaceService.getById(spaceUser.getSpaceId());
        if (space == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND_ERROR, "未找到空间信息");
        }
        return spaceUserAuthManager.getPermissionList(space, loginUser);
    }

    /**
     * 从当前请求的注解声明中解析资源类型与资源 id
     */
    private SpaceAuthResource resolveResource() {
        ServletRequestAttributes attributes = (ServletRequestAttributes) RequestContextHolder.getRequestAttributes();
        if (attributes == null) {
            return SpaceAuthResource.none();
        }
        HttpServletRequest request = attributes.getRequest();
        HandlerMethod handlerMethod = (HandlerMethod) request.getAttribute(HandlerMapping.BEST_MATCHING_HANDLER_ATTRIBUTE);
        if (handlerMethod == null) {
            return SpaceAuthResource.none();
        }
        SaSpaceCheckPermission annotation = handlerMethod.getMethodAnnotation(SaSpaceCheckPermission.class);
        if (annotation == null || annotation.resource() == SpaceResourceType.NONE) {
            return SpaceAuthResource.none();
        }
        Long resourceId = getResourceId(request, annotation.resourceIdParam());
        return new SpaceAuthResource(annotation.resource(), resourceId, annotation.resourceRequired());
    }

    /**
     * 从查询参数或 JSON 请求体中读取资源 id
     */
    private Long getResourceId(HttpServletRequest request, String paramName) {
        String value = request.getParameter(paramName);
        if (StrUtil.isBlank(value)) {
            String contentType = request.getContentType();
            if (contentType != null && contentType.toLowerCase().startsWith(ContentType.JSON.getValue())) {
                String body = ServletUtil.getBody(request);
                if (StrUtil.isNotBlank(body)) {
                    Object bodyValue = JSONUtil.parseObj(body).get(paramName);
                    value = bodyValue == null ? null : String.valueOf(bodyValue);
                }
            }
        }
        if (StrUtil.isBlank(value)) {
            return null;
        }
        try {
            return Long.valueOf(value.trim());
        } catch (NumberFormatException e) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR, "资源 id 格式不正确");
        }
    }

    /**
     * 本次请求的鉴权资源
     */
    @Getter
    @RequiredArgsConstructor
    private static class SpaceAuthResource {
        private final SpaceResourceType type;
        private final Long id;
        private final boolean required;

        private static SpaceAuthResource none() {
            return new SpaceAuthResource(SpaceResourceType.NONE, null, false);
        }
    }
}
