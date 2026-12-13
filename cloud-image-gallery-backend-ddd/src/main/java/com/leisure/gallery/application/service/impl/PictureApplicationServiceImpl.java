package com.leisure.gallery.application.service.impl;

import cn.hutool.core.bean.BeanUtil;
import cn.hutool.core.collection.CollUtil;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.leisure.gallery.application.service.PictureApplicationService;
import com.leisure.gallery.application.service.UserApplicationService;
import com.leisure.gallery.domain.picture.entity.Picture;
import com.leisure.gallery.domain.picture.repository.PictureRepository;
import com.leisure.gallery.domain.picture.service.PictureDomainService;
import com.leisure.gallery.domain.picture.valueobject.PictureBatchEditCommand;
import com.leisure.gallery.domain.picture.valueobject.PictureBatchFetchCommand;
import com.leisure.gallery.domain.picture.valueobject.PictureQuery;
import com.leisure.gallery.domain.picture.valueobject.PictureReviewCommand;
import com.leisure.gallery.domain.picture.valueobject.PictureUploadCommand;
import com.leisure.gallery.domain.user.entity.User;
import com.leisure.gallery.infrastructure.api.aliyunai.model.CreateOutPaintingTaskResponse;
import com.leisure.gallery.infrastructure.exception.BusinessException;
import com.leisure.gallery.infrastructure.exception.ErrorCode;
import com.leisure.gallery.interfaces.dto.picture.CreatePictureOutPaintingTaskRequest;
import com.leisure.gallery.interfaces.dto.picture.PictureEditByBatchRequest;
import com.leisure.gallery.interfaces.dto.picture.PictureQueryRequest;
import com.leisure.gallery.interfaces.dto.picture.PictureReviewRequest;
import com.leisure.gallery.interfaces.dto.picture.PictureUploadByBatchRequest;
import com.leisure.gallery.interfaces.dto.picture.PictureUploadRequest;
import com.leisure.gallery.interfaces.vo.picture.PictureVO;
import com.leisure.gallery.interfaces.vo.user.UserVO;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import javax.annotation.Resource;
import javax.servlet.http.HttpServletRequest;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 图片应用服务实现：负责 DTO/VO 与领域对象的转换，以及用例编排
 */
@Slf4j
@Service
public class PictureApplicationServiceImpl implements PictureApplicationService {

    @Resource
    private PictureDomainService pictureDomainService;

    @Resource
    private PictureRepository pictureRepository;

    @Resource
    private UserApplicationService userApplicationService;

    @Override
    public void validPicture(Picture picture) {
        if (picture == null) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR);
        }
        picture.validPicture();
    }

    @Override
    public PictureVO uploadPicture(Object inputSource, PictureUploadRequest pictureUploadRequest, User loginUser) {
        PictureUploadCommand command = new PictureUploadCommand();
        if (pictureUploadRequest != null) {
            BeanUtil.copyProperties(pictureUploadRequest, command);
        }
        Picture picture = pictureDomainService.uploadPicture(inputSource, command, loginUser);
        return PictureVO.objToVo(picture);
    }

    @Override
    public PictureVO getPictureVO(Picture picture, HttpServletRequest request) {
        // 对象转封装类
        PictureVO pictureVO = PictureVO.objToVo(picture);
        // 关联查询用户信息
        Long userId = picture.getUserId();
        if (userId != null && userId > 0) {
            User user = userApplicationService.getUserById(userId);
            UserVO userVO = userApplicationService.getUserVO(user);
            pictureVO.setUser(userVO);
        }
        return pictureVO;
    }

    @Override
    public Page<PictureVO> getPictureVOPage(Page<Picture> picturePage, HttpServletRequest request) {
        List<Picture> pictureList = picturePage.getRecords();
        Page<PictureVO> pictureVOPage = new Page<>(picturePage.getCurrent(), picturePage.getSize(), picturePage.getTotal());
        if (CollUtil.isEmpty(pictureList)) {
            return pictureVOPage;
        }
        // 对象列表 => 封装对象列表
        List<PictureVO> pictureVOList = pictureList.stream()
                .map(PictureVO::objToVo)
                .collect(Collectors.toList());
        // 1. 关联查询用户信息
        Set<Long> userIdSet = pictureList.stream().map(Picture::getUserId).collect(Collectors.toSet());
        Map<Long, List<User>> userIdUserListMap = userApplicationService.listByIds(userIdSet).stream()
                .collect(Collectors.groupingBy(User::getId));
        // 2. 填充信息
        pictureVOList.forEach(pictureVO -> {
            Long userId = pictureVO.getUserId();
            User user = null;
            if (userIdUserListMap.containsKey(userId)) {
                user = userIdUserListMap.get(userId).get(0);
            }
            pictureVO.setUser(userApplicationService.getUserVO(user));
        });
        pictureVOPage.setRecords(pictureVOList);
        return pictureVOPage;
    }

    @Override
    public Page<Picture> pagePictures(PictureQueryRequest pictureQueryRequest) {
        PictureQuery query = new PictureQuery();
        if (pictureQueryRequest != null) {
            BeanUtil.copyProperties(pictureQueryRequest, query);
        }
        long current = pictureQueryRequest == null ? 1 : pictureQueryRequest.getCurrent();
        long size = pictureQueryRequest == null ? 10 : pictureQueryRequest.getPageSize();
        return pictureRepository.page(new Page<>(current, size), query);
    }

    @Override
    public Picture getPictureById(long id) {
        return pictureRepository.getById(id);
    }

    @Override
    public boolean updatePicture(Picture picture) {
        return pictureRepository.updateById(picture);
    }

    @Override
    public void doPictureReview(PictureReviewRequest pictureReviewRequest, User loginUser) {
        PictureReviewCommand command = new PictureReviewCommand();
        BeanUtil.copyProperties(pictureReviewRequest, command);
        pictureDomainService.doPictureReview(command, loginUser);
    }

    @Override
    public void fillReviewParams(Picture picture, User loginUser) {
        pictureDomainService.fillReviewParams(picture, loginUser);
    }

    @Override
    public Integer uploadPictureByBatch(PictureUploadByBatchRequest pictureUploadByBatchRequest, User loginUser) {
        PictureBatchFetchCommand command = new PictureBatchFetchCommand();
        BeanUtil.copyProperties(pictureUploadByBatchRequest, command);
        return pictureDomainService.uploadPictureByBatch(command, loginUser);
    }

    @Override
    public void clearPictureFile(Picture oldPicture) {
        pictureDomainService.clearPictureFile(oldPicture);
    }

    @Override
    public void deletePicture(long pictureId, User loginUser) {
        pictureDomainService.deletePicture(pictureId, loginUser);
    }

    @Override
    public void editPicture(Picture picture, User loginUser) {
        pictureDomainService.editPicture(picture, loginUser);
    }

    @Override
    public void checkPictureAuth(User loginUser, Picture picture) {
        pictureDomainService.checkPictureAuth(loginUser, picture);
    }

    @Override
    public List<PictureVO> searchPictureByColor(Long spaceId, String picColor, User loginUser) {
        return pictureDomainService.searchPictureByColor(spaceId, picColor, loginUser).stream()
                .map(PictureVO::objToVo)
                .collect(Collectors.toList());
    }

    @Override
    public void editPictureByBatch(PictureEditByBatchRequest pictureEditByBatchRequest, User loginUser) {
        PictureBatchEditCommand command = new PictureBatchEditCommand();
        BeanUtil.copyProperties(pictureEditByBatchRequest, command);
        pictureDomainService.editPictureByBatch(command, loginUser);
    }

    @Override
    public CreateOutPaintingTaskResponse createPictureOutPaintingTask(CreatePictureOutPaintingTaskRequest request, User loginUser) {
        if (request == null || request.getPictureId() == null) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR);
        }
        return pictureDomainService.createPictureOutPaintingTask(request.getPictureId(), request.getParameters(), loginUser);
    }
}
