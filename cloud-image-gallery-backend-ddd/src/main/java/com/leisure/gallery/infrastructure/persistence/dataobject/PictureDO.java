package com.leisure.gallery.infrastructure.persistence.dataobject;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serializable;
import java.util.Date;

/**
 * 图片持久化对象
 * <p>
 * MyBatis-Plus 注解只允许出现在 infrastructure 的 DO 上，领域实体保持纯净
 */
@Data
@TableName(value = "picture")
public class PictureDO implements Serializable {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private String url;

    private String thumbnailUrl;

    private String name;

    private String introduction;

    private String category;

    private String tags;

    private Long picSize;

    private Integer picWidth;

    private Integer picHeight;

    private Double picScale;

    private String picFormat;

    private String picColor;

    private Long userId;

    private Long spaceId;

    private Integer reviewStatus;

    private String reviewMessage;

    private Long reviewerId;

    private Date reviewTime;

    private Date createTime;

    private Date editTime;

    private Date updateTime;

    @TableLogic
    private Integer isDelete;

    private static final long serialVersionUID = 1L;
}
