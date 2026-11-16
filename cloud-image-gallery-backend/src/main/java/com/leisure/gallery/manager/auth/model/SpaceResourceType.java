package com.leisure.gallery.manager.auth.model;

/**
 * 空间鉴权资源类型
 * <p>
 * 权限校验前先确定本次请求真正操作的资源，避免从请求体中同时读取 spaceId、pictureId 等多个字段，
 * 造成“校验的资源”和“实际操作的资源”不一致（越权）。
 */
public enum SpaceResourceType {

    /**
     * 不依赖具体资源（公共图库）
     */
    NONE,

    /**
     * 空间资源，资源 id 为 spaceId
     */
    SPACE,

    /**
     * 图片资源，根据图片所属空间进行校验
     */
    PICTURE,

    /**
     * 空间成员资源，根据成员所属空间进行校验
     */
    SPACE_USER
}
