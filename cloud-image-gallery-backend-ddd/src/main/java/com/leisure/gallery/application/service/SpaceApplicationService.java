package com.leisure.gallery.application.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.leisure.gallery.domain.space.entity.Space;
import com.leisure.gallery.domain.user.entity.User;
import com.leisure.gallery.interfaces.dto.space.SpaceAddRequest;
import com.leisure.gallery.interfaces.dto.space.SpaceQueryRequest;
import com.leisure.gallery.interfaces.vo.space.SpaceVO;

import javax.servlet.http.HttpServletRequest;
import java.util.Collection;
import java.util.List;

/**
 * 空间应用服务
 */
public interface SpaceApplicationService {

    long addSpace(SpaceAddRequest spaceAddRequest, User loginUser);

    SpaceVO getSpaceVO(Space space, HttpServletRequest request);

    Page<SpaceVO> getSpaceVOPage(Page<Space> spacePage, HttpServletRequest request);

    /**
     * 分页查询空间
     */
    Page<Space> pageSpaces(SpaceQueryRequest spaceQueryRequest);

    Space getSpaceById(long id);

    boolean updateSpace(Space space);

    boolean removeSpaceById(long id);

    List<Space> listSpacesByIds(Collection<Long> ids);

    void fillSpaceBySpaceLevel(Space space);

    void checkSpaceAuth(User loginUser, Space space);
}
