package com.leisure.gallery.model.enums;

import lombok.Getter;

/**
 * 批量导入任务状态
 *
 * @author leisure
 */
@Getter
public enum ImportTaskStatusEnum {

    PENDING("PENDING", "待执行"),
    RUNNING("RUNNING", "执行中"),
    SUCCESS("SUCCESS", "全部成功"),
    PARTIAL_SUCCESS("PARTIAL_SUCCESS", "部分成功"),
    FAILED("FAILED", "失败");

    private final String value;

    private final String text;

    ImportTaskStatusEnum(String value, String text) {
        this.value = value;
        this.text = text;
    }

    /**
     * 是否为终态（终态后不再变更）
     */
    public boolean isFinished() {
        return this == SUCCESS || this == PARTIAL_SUCCESS || this == FAILED;
    }
}
