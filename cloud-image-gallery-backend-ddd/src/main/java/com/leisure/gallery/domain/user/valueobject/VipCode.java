package com.leisure.gallery.domain.user.valueobject;

import lombok.Data;

import java.io.Serializable;

/**
 * 会员兑换码（领域值对象）
 */
@Data
public class VipCode implements Serializable {

    /**
     * 兑换码
     */
    private String code;

    /**
     * 是否已被使用
     */
    private boolean hasUsed;

    private static final long serialVersionUID = 1L;
}
