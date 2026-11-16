package com.leisure.gallery.model.enums;

import cn.hutool.core.util.StrUtil;
import lombok.Getter;

/**
 * 批量导入任务类型
 *
 * @author leisure
 */
@Getter
public enum ImportTaskTypeEnum {

    SCRAPE("SCRAPE", "关键词抓取"),
    URL_LIST("URL_LIST", "URL 列表导入");

    private final String value;

    private final String text;

    ImportTaskTypeEnum(String value, String text) {
        this.value = value;
        this.text = text;
    }

    /**
     * 解析任务类型，未传时默认关键词抓取
     */
    public static ImportTaskTypeEnum getEnumByValue(String value) {
        for (ImportTaskTypeEnum typeEnum : values()) {
            if (StrUtil.equals(typeEnum.value, value)) {
                return typeEnum;
            }
        }
        return null;
    }
}
