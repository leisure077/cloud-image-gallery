package com.leisure.gallery.domain.picture.valueobject;

import lombok.Data;

import java.io.Serializable;

/**
 * 图片审核命令
 */
@Data
public class PictureReviewCommand implements Serializable {

    /**
     * 图片 id
     */
    private Long id;

    /**
     * 审核状态
     */
    private Integer reviewStatus;

    /**
     * 审核信息
     */
    private String reviewMessage;

    private static final long serialVersionUID = 1L;
}
