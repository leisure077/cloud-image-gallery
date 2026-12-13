package com.leisure.gallery.domain.picture.service;

import com.leisure.gallery.domain.picture.entity.Picture;
import com.leisure.gallery.domain.picture.valueobject.PictureBatchEditCommand;
import com.leisure.gallery.domain.picture.valueobject.PictureBatchFetchCommand;
import com.leisure.gallery.domain.picture.valueobject.PictureReviewCommand;
import com.leisure.gallery.domain.picture.valueobject.PictureUploadCommand;
import com.leisure.gallery.domain.user.entity.User;
import com.leisure.gallery.infrastructure.api.aliyunai.model.CreateOutPaintingTaskRequest;
import com.leisure.gallery.infrastructure.api.aliyunai.model.CreateOutPaintingTaskResponse;

import java.util.List;

/**
 * 图片领域服务
 * <p>
 * 入参只使用领域对象，不感知 interfaces 层的 DTO / VO
 */
public interface PictureDomainService {

    /**
     * 上传图片（新增或覆盖）
     *
     * @param inputSource 文件输入源（MultipartFile 或 url 字符串）
     * @param command     上传命令
     * @param loginUser   当前登录用户
     * @return 上传后的图片领域对象
     */
    Picture uploadPicture(Object inputSource, PictureUploadCommand command, User loginUser);

    /**
     * 图片审核
     */
    void doPictureReview(PictureReviewCommand command, User loginUser);

    /**
     * 填充审核参数
     */
    void fillReviewParams(Picture picture, User loginUser);

    /**
     * 批量抓取和创建图片
     *
     * @return 成功创建的图片数
     */
    Integer uploadPictureByBatch(PictureBatchFetchCommand command, User loginUser);

    /**
     * 清理图片文件
     */
    void clearPictureFile(Picture oldPicture);

    /**
     * 删除图片
     */
    void deletePicture(long pictureId, User loginUser);

    /**
     * 编辑图片
     */
    void editPicture(Picture picture, User loginUser);

    /**
     * 校验空间图片的权限
     */
    void checkPictureAuth(User loginUser, Picture picture);

    /**
     * 根据颜色搜索图片
     */
    List<Picture> searchPictureByColor(Long spaceId, String picColor, User loginUser);

    /**
     * 批量编辑图片
     */
    void editPictureByBatch(PictureBatchEditCommand command, User loginUser);

    /**
     * 创建 AI 扩图任务
     */
    CreateOutPaintingTaskResponse createPictureOutPaintingTask(long pictureId,
                                                              CreateOutPaintingTaskRequest.Parameters parameters,
                                                              User loginUser);
}
