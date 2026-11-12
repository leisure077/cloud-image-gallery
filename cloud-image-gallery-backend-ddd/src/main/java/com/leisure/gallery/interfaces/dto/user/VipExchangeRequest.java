package com.leisure.gallery.interfaces.dto.user;

import lombok.Data;

import java.io.Serializable;

/**
 * 会员兑换请求
 */
@Data
public class VipExchangeRequest implements Serializable {

    /**
     * 会员兑换码
     */
    private String vipCode;

    private static final long serialVersionUID = 1L;
}
