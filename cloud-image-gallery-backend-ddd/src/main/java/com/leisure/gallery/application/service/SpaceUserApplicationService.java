package com.leisure.gallery.application.service;

import com.leisure.gallery.domain.space.entity.SpaceUser;
import com.leisure.gallery.interfaces.dto.spaceuser.SpaceUserAddRequest;
import com.leisure.gallery.interfaces.dto.spaceuser.SpaceUserQueryRequest;
import com.leisure.gallery.interfaces.vo.space.SpaceUserVO;

import javax.servlet.http.HttpServletRequest;
import java.util.List;

/**
 * 空间成员应用服务
 */
public interface SpaceUserApplicationService {

    long addSpaceUser(SpaceUserAddRequest spaceUserAddRequest);

    void validSpaceUser(SpaceUser spaceUser, boolean add);

    SpaceUserVO getSpaceUserVO(SpaceUser spaceUser, HttpServletRequest request);

    List<SpaceUserVO> getSpaceUserVOList(List<SpaceUser> spaceUserList);

    SpaceUser getSpaceUserById(long id);

    boolean saveSpaceUser(SpaceUser spaceUser);

    boolean updateSpaceUser(SpaceUser spaceUser);

    boolean removeSpaceUserById(long id);

    SpaceUser getOneSpaceUser(SpaceUserQueryRequest queryRequest);

    List<SpaceUser> listSpaceUsers(SpaceUserQueryRequest queryRequest);

    SpaceUser getSpaceUserBySpaceAndUser(Long spaceId, Long userId);
}
