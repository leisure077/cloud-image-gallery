package com.leisure.gallery.shared.utils;

import cn.hutool.core.util.StrUtil;
import com.leisure.gallery.infrastructure.exception.ErrorCode;
import com.leisure.gallery.infrastructure.exception.ThrowUtils;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

/**
 * 排序字段白名单工具
 * <p>
 * 前端传入的 sortField 会被 MyBatis-Plus 直接拼接到 ORDER BY 子句中，
 * 若不做白名单校验，攻击者可构造恶意字段名造成 SQL 注入。
 * 本工具统一维护"前端字段名 => 数据库列名"的白名单映射，
 * 不在白名单内的字段一律抛出参数错误。
 */
public final class SqlSortUtils {

    private SqlSortUtils() {
    }

    /**
     * 图片表允许排序的字段（前端字段名 => 数据库列名）
     */
    public static final Map<String, String> PICTURE_SORT_FIELDS;

    /**
     * 空间表允许排序的字段
     */
    public static final Map<String, String> SPACE_SORT_FIELDS;

    /**
     * 用户表允许排序的字段
     */
    public static final Map<String, String> USER_SORT_FIELDS;

    static {
        Map<String, String> picture = new HashMap<>();
        picture.put("id", "id");
        picture.put("name", "name");
        picture.put("introduction", "introduction");
        picture.put("category", "category");
        picture.put("picSize", "picSize");
        picture.put("picWidth", "picWidth");
        picture.put("picHeight", "picHeight");
        picture.put("picScale", "picScale");
        picture.put("picFormat", "picFormat");
        picture.put("userId", "userId");
        picture.put("reviewStatus", "reviewStatus");
        picture.put("reviewerId", "reviewerId");
        picture.put("spaceId", "spaceId");
        picture.put("editTime", "editTime");
        picture.put("createTime", "createTime");
        PICTURE_SORT_FIELDS = Collections.unmodifiableMap(picture);

        Map<String, String> space = new HashMap<>();
        space.put("id", "id");
        space.put("spaceName", "spaceName");
        space.put("spaceLevel", "spaceLevel");
        space.put("spaceType", "spaceType");
        space.put("userId", "userId");
        space.put("totalCount", "totalCount");
        space.put("totalSize", "totalSize");
        space.put("editTime", "editTime");
        space.put("createTime", "createTime");
        SPACE_SORT_FIELDS = Collections.unmodifiableMap(space);

        Map<String, String> user = new HashMap<>();
        user.put("id", "id");
        user.put("userName", "userName");
        user.put("userAccount", "userAccount");
        user.put("userProfile", "userProfile");
        user.put("userRole", "userRole");
        user.put("editTime", "editTime");
        user.put("createTime", "createTime");
        USER_SORT_FIELDS = Collections.unmodifiableMap(user);
    }

    /**
     * 校验并转换排序字段，不在白名单内直接抛出参数错误
     *
     * @param sortField 前端传入的排序字段
     * @param whitelist 该表允许排序的白名单映射
     * @return 数据库列名；sortField 为空时返回 null（不排序）
     */
    public static String validateSortField(String sortField, Map<String, String> whitelist) {
        if (StrUtil.isBlank(sortField)) {
            return null;
        }
        String column = whitelist.get(sortField);
        ThrowUtils.throwIf(column == null, ErrorCode.PARAMS_ERROR, "不支持的排序字段");
        return column;
    }

    /**
     * 判断是否升序（兼容 antd 的 ascend/descend 取值）
     * sortOrder 为 null 或非法值时默认降序，避免 NPE
     */
    public static boolean isAscend(String sortOrder) {
        return "ascend".equals(sortOrder);
    }
}
