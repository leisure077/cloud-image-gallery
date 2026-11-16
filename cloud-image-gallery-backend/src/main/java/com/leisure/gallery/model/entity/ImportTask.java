package com.leisure.gallery.model.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serializable;
import java.util.Date;

/**
 * 批量导入任务
 *
 * @author leisure
 */
@TableName(value = "import_task")
@Data
public class ImportTask implements Serializable {

    /**
     * id
     */
    @TableId(type = IdType.AUTO)
    private Long id;

    /**
     * 提交用户 id
     */
    private Long userId;

    /**
     * 任务类型：SCRAPE-关键词抓取 / URL_LIST-URL 列表导入
     */
    private String taskType;

    /**
     * 任务来源参数（JSON）
     */
    private String source;

    /**
     * 任务状态：PENDING/RUNNING/SUCCESS/PARTIAL_SUCCESS/FAILED
     */
    private String status;

    /**
     * 计划导入数量
     */
    private Integer totalCount;

    /**
     * 成功数量
     */
    private Integer successCount;

    /**
     * 失败数量
     */
    private Integer failCount;

    /**
     * 失败原因 / 最后一次错误信息
     */
    private String errorMessage;

    /**
     * 创建时间
     */
    private Date createTime;

    /**
     * 更新时间
     */
    private Date updateTime;

    /**
     * 完成时间
     */
    private Date finishTime;

    /**
     * 是否删除
     */
    @TableLogic
    private Integer isDelete;

    @TableField(exist = false)
    private static final long serialVersionUID = 1L;
}
