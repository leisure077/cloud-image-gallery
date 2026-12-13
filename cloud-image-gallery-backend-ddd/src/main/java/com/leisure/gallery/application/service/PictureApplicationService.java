package com.leisure.gallery.application.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.leisure.gallery.domain.picture.entity.Picture;
import com.leisure.gallery.domain.user.entity.User;
import com.leisure.gallery.infrastructure.api.aliyunai.model.CreateOutPaintingTaskResponse;
import com.leisure.gallery.interfaces.dto.picture.CreatePictureOutPaintingTaskRequest;
import com.leisure.gallery.interfaces.dto.picture.PictureEditByBatchRequest;
import com.leisure.gallery.interfaces.dto.picture.PictureQueryRequest;
import com.leisure.gallery.interfaces.dto.picture.PictureReviewRequest;
import com.leisure.gallery.interfaces.dto.picture.PictureUploadByBatchRequest;
import com.leisure.gallery.interfaces.dto.picture.PictureUploadRequest;
import com.leisure.gallery.interfaces.vo.picture.PictureVO;

import javax.servlet.http.HttpServletRequest;
import java.util.List;

/**
 * 图片应用服务（接口适配 + 用例编排）
 */
public interface PictureApplicationService {

    void validPicture(Picture picture);

    PictureVO uploadPicture(Object inputSource, PictureUploadRequest pictureUploadRequest, User loginUser);

    PictureVO getPictureVO(Picture picture, HttpServletRequest request);

    Page<PictureVO> getPictureVOPage(Page<Picture> picturePage, HttpServletRequest request);

    /**
     * 分页查询图片
     */
    Page<Picture> pagePictures(PictureQueryRequest pictureQueryRequest);

    /**
     * 根据 id 查询图片
     */
    Picture getPictureById(long id);

    /**
     * 更新图片
     */
    boolean updatePicture(Picture picture);

    void doPictureReview(PictureReviewRequest pictureReviewRequest, User loginUser);

    void fillReviewParams(Picture picture, User loginUser);

    Integer uploadPictureByBatch(PictureUploadByBatchRequest pictureUploadByBatchRequest, User loginUser);

    void clearPictureFile(Picture oldPicture);

    void deletePicture(long pictureId, User loginUser);

    void editPicture(Picture picture, User loginUser);

    void checkPictureAuth(User loginUser, Picture picture);

    List<PictureVO> searchPictureByColor(Long spaceId, String picColor, User loginUser);

    void editPictureByBatch(PictureEditByBatchRequest pictureEditByBatchRequest, User loginUser);

    CreateOutPaintingTaskResponse createPictureOutPaintingTask(CreatePictureOutPaintingTaskRequest request, User loginUser);
}
