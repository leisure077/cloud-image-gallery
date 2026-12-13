package com.leisure.gallery.domain.picture.valueobject;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;

/**
 * 图片上传时段统计结果
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class PicturePeriodStat implements Serializable {

    private String period;

    private Long count;

    private static final long serialVersionUID = 1L;
}
