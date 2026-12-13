package com.leisure.gallery.domain.space.entity;

import java.io.Serializable;
import java.util.Date;
import lombok.Data;

/**
 * 空间用户关联（领域实体，不携带任何持久化框架注解）
 */
@Data
public class SpaceUser implements Serializable {
    /**
     * id
     */
    private Long id;

    /**
     * 空间 id
     */
    private Long spaceId;

    /**
     * 用户 id
     */
    private Long userId;

    /**
     * 空间角色：viewer/editor/admin
     */
    private String spaceRole;

    /**
     * 创建时间
     */
    private Date createTime;

    /**
     * 更新时间
     */
    private Date updateTime;

    private static final long serialVersionUID = 1L;
}