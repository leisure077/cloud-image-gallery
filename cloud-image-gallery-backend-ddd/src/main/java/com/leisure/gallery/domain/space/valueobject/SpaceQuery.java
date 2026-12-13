package com.leisure.gallery.domain.space.valueobject;

import lombok.Data;

import java.io.Serializable;

/**
 * 空间查询条件（领域查询对象）
 */
@Data
public class SpaceQuery implements Serializable {

    private Long id;

    private Long userId;

    private String spaceName;

    private Integer spaceLevel;

    private Integer spaceType;

    private String sortField;

    private String sortOrder;

    private static final long serialVersionUID = 1L;
}
