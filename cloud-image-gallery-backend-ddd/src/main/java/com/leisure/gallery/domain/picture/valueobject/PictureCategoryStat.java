package com.leisure.gallery.domain.picture.valueobject;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;

/**
 * 图片分类统计结果
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class PictureCategoryStat implements Serializable {

    private String category;

    private Long count;

    private Long totalSize;

    private static final long serialVersionUID = 1L;
}
