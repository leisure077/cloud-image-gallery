package com.leisure.gallery.interfaces.dto.user;

import lombok.Data;

import java.io.Serializable;

/**
 * 会员兑换码（用于 VIP 会员兑换功能的码表条目）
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
