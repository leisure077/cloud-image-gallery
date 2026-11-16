package com.leisure.gallery.manager.upload;

import cn.hutool.core.io.FileUtil;
import cn.hutool.core.util.StrUtil;
import com.leisure.gallery.exception.ErrorCode;
import com.leisure.gallery.exception.ThrowUtils;
import org.springframework.stereotype.Service;

import java.io.File;

/**
 * URL 图片上传
 */
@Service
public class UrlPictureUpload extends PictureUploadTemplate {

    /**
     * 图片最大 2MB
     */
    private static final long MAX_IMAGE_SIZE = 2L * 1024 * 1024;

    @Override
    protected void validPicture(Object inputSource) {
        String fileUrl = (String) inputSource;
        // 1. 校验非空
        ThrowUtils.throwIf(StrUtil.isBlank(fileUrl), ErrorCode.PARAMS_ERROR, "文件地址为空");
        // 2. 校验 URL 语法、协议、端口等基础约束；真实 IP 在下载时逐跳校验
        SsrfSafeUrlFetcher.validateUrl(fileUrl);
    }

    @Override
    protected String getOriginFilename(Object inputSource) {
        String fileUrl = (String) inputSource;
        return FileUtil.mainName(fileUrl);
    }

    @Override
    protected void processFile(Object inputSource, File file) throws Exception {
        String fileUrl = (String) inputSource;
        // 逐跳校验真实 IP 后下载，禁止内网地址与 DNS Rebinding
        SsrfSafeUrlFetcher.download(fileUrl, file, MAX_IMAGE_SIZE);
    }
}
