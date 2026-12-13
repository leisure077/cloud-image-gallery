package com.leisure.gallery.domain.picture.valueobject;

import lombok.Data;

import java.io.Serializable;

/**
 * 批量抓取图片命令
 */
@Data
public class PictureBatchFetchCommand implements Serializable {

    /**
     * 搜索词
     */
    private String searchText;

    /**
     * 抓取数量
     */
    private Integer count;

    /**
     * 图片名称前缀
     */
    private String namePrefix;

    private static final long serialVersionUID = 1L;
}
