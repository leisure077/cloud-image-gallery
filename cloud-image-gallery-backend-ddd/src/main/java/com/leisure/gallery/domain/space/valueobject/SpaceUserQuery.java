package com.leisure.gallery.domain.space.valueobject;

import lombok.Data;

import java.io.Serializable;

/**
 * 空间成员查询条件（领域查询对象）
 */
@Data
public class SpaceUserQuery implements Serializable {

    private Long id;

    private Long spaceId;

    private Long userId;

    private String spaceRole;

    private static final long serialVersionUID = 1L;
}
