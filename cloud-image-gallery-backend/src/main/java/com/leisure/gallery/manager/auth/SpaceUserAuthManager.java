package com.leisure.gallery.manager.auth;

import cn.hutool.core.io.resource.ResourceUtil;
import cn.hutool.core.util.StrUtil;
import cn.hutool.json.JSONUtil;
import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import com.leisure.gallery.manager.auth.model.SpaceUserAuthConfig;
import com.leisure.gallery.manager.auth.model.SpaceUserPermissionConstant;
import com.leisure.gallery.manager.auth.model.SpaceUserRole;
import com.leisure.gallery.model.entity.Space;
import com.leisure.gallery.model.entity.SpaceUser;
import com.leisure.gallery.model.entity.User;
import com.leisure.gallery.model.enums.SpaceRoleEnum;
import com.leisure.gallery.service.SpaceUserService;
import com.leisure.gallery.service.UserService;
import org.springframework.stereotype.Component;

import javax.annotation.Resource;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;

/**
 * 空间成员权限管理
 * <p>
 * 权限模型与空间类型解耦：私有空间与团队空间统一按“所有者 + 空间成员角色”计算权限。
 * 私有空间默认只有所有者，后续通过成员表即可实现分享协作。
 */
@Component
public class SpaceUserAuthManager {

    @Resource
    private UserService userService;

    @Resource
    private SpaceUserService spaceUserService;

    public static final SpaceUserAuthConfig SPACE_USER_AUTH_CONFIG;

    /**
     * 公共图库普通用户默认权限：可查看、可上传
     */
    private static final List<String> PUBLIC_PERMISSIONS = Collections.unmodifiableList(
            Arrays.asList(SpaceUserPermissionConstant.PICTURE_VIEW, SpaceUserPermissionConstant.PICTURE_UPLOAD)
    );

    /**
     * 角色 -> 权限码，启动时从配置文件加载
     */
    private static final Map<String, List<String>> ROLE_PERMISSION_MAP;

    static {
        String json = ResourceUtil.readUtf8Str("biz/spaceUserAuthConfig.json");
        SPACE_USER_AUTH_CONFIG = JSONUtil.toBean(json, SpaceUserAuthConfig.class);
        Map<String, List<String>> rolePermissionMap = new HashMap<>();
        for (SpaceUserRole role : SPACE_USER_AUTH_CONFIG.getRoles()) {
            rolePermissionMap.put(role.getKey(), Collections.unmodifiableList(new ArrayList<>(role.getPermissions())));
        }
        ROLE_PERMISSION_MAP = Collections.unmodifiableMap(rolePermissionMap);
    }

    /**
     * 空间成员权限缓存，key: spaceId:userId
     * <p>
     * 成员角色变更时主动失效；短 TTL 作为兜底，避免脏权限长期存在。
     */
    private final Cache<String, List<String>> memberPermissionCache = Caffeine.newBuilder()
            .expireAfterWrite(1, TimeUnit.MINUTES)
            .maximumSize(10_000)
            .build();

    /**
     * 根据角色获取权限列表
     *
     * @param spaceUserRole 空间角色
     * @return 权限码列表
     */
    public List<String> getPermissionsByRole(String spaceUserRole) {
        if (StrUtil.isBlank(spaceUserRole)) {
            return new ArrayList<>();
        }
        List<String> permissions = ROLE_PERMISSION_MAP.get(spaceUserRole);
        return permissions == null ? new ArrayList<>() : new ArrayList<>(permissions);
    }

    /**
     * 获取用户对指定空间的权限列表
     * <p>
     * 计算顺序：平台管理员 > 空间所有者 > 空间成员角色；非成员无权限。
     *
     * @param space     空间，为空表示公共图库
     * @param loginUser 登录用户
     * @return 权限码列表
     */
    public List<String> getPermissionList(Space space, User loginUser) {
        if (loginUser == null) {
            return new ArrayList<>();
        }
        // 平台管理员拥有全部空间权限
        if (userService.isAdmin(loginUser)) {
            return getPermissionsByRole(SpaceRoleEnum.ADMIN.getValue());
        }
        // 公共图库仅可查看
        if (space == null) {
            return Collections.singletonList(SpaceUserPermissionConstant.PICTURE_VIEW);
        }
        // 空间所有者拥有全部权限
        if (space.getUserId() != null && space.getUserId().equals(loginUser.getId())) {
            return getPermissionsByRole(SpaceRoleEnum.ADMIN.getValue());
        }
        // 其他用户按空间成员角色授权（私有空间分享后同样走这里）
        return getMemberPermissions(space.getId(), loginUser.getId());
    }

    /**
     * 获取公共图库场景下的权限列表
     *
     * @param loginUser 登录用户
     * @return 权限码列表
     */
    public List<String> getPublicPermissionList(User loginUser) {
        if (loginUser == null) {
            return new ArrayList<>();
        }
        if (userService.isAdmin(loginUser)) {
            return getPermissionsByRole(SpaceRoleEnum.ADMIN.getValue());
        }
        return new ArrayList<>(PUBLIC_PERMISSIONS);
    }

    /**
     * 失效指定成员的空间权限缓存
     *
     * @param spaceId 空间 id
     * @param userId  用户 id
     */
    public void evictPermission(Long spaceId, Long userId) {
        if (spaceId != null && userId != null) {
            memberPermissionCache.invalidate(buildCacheKey(spaceId, userId));
        }
    }

    /**
     * 查询成员权限（带缓存）
     */
    private List<String> getMemberPermissions(Long spaceId, Long userId) {
        return memberPermissionCache.get(buildCacheKey(spaceId, userId), key -> {
            SpaceUser spaceUser = spaceUserService.lambdaQuery()
                    .eq(SpaceUser::getSpaceId, spaceId)
                    .eq(SpaceUser::getUserId, userId)
                    .one();
            if (spaceUser == null) {
                return Collections.emptyList();
            }
            return getPermissionsByRole(spaceUser.getSpaceRole());
        });
    }

    private String buildCacheKey(Long spaceId, Long userId) {
        return spaceId + ":" + userId;
    }
}
