package com.leisure.gallery.domain.user.valueobject;

import lombok.Data;

import java.io.Serializable;

/**
 * 用户查询条件（领域查询对象）
 */
@Data
public class UserQuery implements Serializable {

    private Long id;

    private String userName;

    private String userAccount;

    private String userProfile;

    private String userRole;

    private String sortField;

    private String sortOrder;

    private static final long serialVersionUID = 1L;
}
