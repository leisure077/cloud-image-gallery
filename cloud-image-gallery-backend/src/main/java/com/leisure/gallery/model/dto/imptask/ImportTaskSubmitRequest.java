package com.leisure.gallery.model.dto.imptask;

import lombok.Data;

import java.io.Serializable;
import java.util.List;

/**
 * 批量导入任务提交请求
 *
 * @author leisure
 */
@Data
public class ImportTaskSubmitRequest implements Serializable {

    /**
     * 任务类型：SCRAPE-关键词抓取 / URL_LIST-URL 列表导入，默认 SCRAPE
     */
    private String taskType;

    /**
     * 搜索词（关键词抓取时必填）
     */
    private String searchText;

    /**
     * 抓取数量（关键词抓取时生效）
     */
    private Integer count = 10;

    /**
     * 图片名称前缀，默认取搜索词
     */
    private String namePrefix;

    /**
     * 待导入的图片 URL 列表（URL 列表导入时必填）
     */
    private List<String> urls;

    private static final long serialVersionUID = 1L;
}
