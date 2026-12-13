package com.leisure.gallery.domain.picture.valueobject;

import lombok.Data;

import java.io.Serializable;
import java.util.Date;
import java.util.List;

/**
 * 图片查询条件（领域查询对象）
 * <p>
 * 用于替代 interfaces 层的查询 DTO，避免领域层反向依赖接口层
 */
@Data
public class PictureQuery implements Serializable {

    private Long id;

    private String name;

    private String introduction;

    private String category;

    private List<String> tags;

    private Long picSize;

    private Integer picWidth;

    private Integer picHeight;

    private Double picScale;

    private String picFormat;

    private String searchText;

    private Long userId;

    private Integer reviewStatus;

    private String reviewMessage;

    private Long reviewerId;

    private Long spaceId;

    /**
     * 是否只查询 spaceId 为 null 的数据（公共图库）
     */
    private boolean nullSpaceId;

    /**
     * 空间分析：是否查询全部空间
     */
    private boolean queryAll;

    /**
     * 空间分析：是否只查询公共图库
     */
    private boolean queryPublic;

    private Date startEditTime;

    private Date endEditTime;

    private String sortField;

    private String sortOrder;

    private static final long serialVersionUID = 1L;
}
