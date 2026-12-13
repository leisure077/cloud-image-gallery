package com.leisure.gallery.application.service.impl;

import cn.hutool.core.bean.BeanUtil;
import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.util.StrUtil;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.leisure.gallery.application.service.SpaceApplicationService;
import com.leisure.gallery.application.service.UserApplicationService;
import com.leisure.gallery.domain.space.entity.Space;
import com.leisure.gallery.domain.space.entity.SpaceUser;
import com.leisure.gallery.domain.space.repository.SpaceRepository;
import com.leisure.gallery.domain.space.repository.SpaceUserRepository;
import com.leisure.gallery.domain.space.service.SpaceDomainService;
import com.leisure.gallery.domain.space.valueobject.SpaceLevelEnum;
import com.leisure.gallery.domain.space.valueobject.SpaceQuery;
import com.leisure.gallery.domain.space.valueobject.SpaceRoleEnum;
import com.leisure.gallery.domain.space.valueobject.SpaceTypeEnum;
import com.leisure.gallery.domain.user.entity.User;
import com.leisure.gallery.infrastructure.exception.BusinessException;
import com.leisure.gallery.infrastructure.exception.ErrorCode;
import com.leisure.gallery.infrastructure.exception.ThrowUtils;
import com.leisure.gallery.interfaces.dto.space.SpaceAddRequest;
import com.leisure.gallery.interfaces.dto.space.SpaceQueryRequest;
import com.leisure.gallery.interfaces.vo.space.SpaceVO;
import com.leisure.gallery.interfaces.vo.user.UserVO;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

import javax.annotation.Resource;
import javax.servlet.http.HttpServletRequest;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 空间应用服务实现
 */
@Service
public class SpaceApplicationServiceImpl implements SpaceApplicationService {

    @Resource
    private SpaceDomainService spaceDomainService;

    @Resource
    private SpaceRepository spaceRepository;

    @Resource
    private SpaceUserRepository spaceUserRepository;

    @Resource
    private UserApplicationService userApplicationService;

    @Resource
    private TransactionTemplate transactionTemplate;

    @Override
    public long addSpace(SpaceAddRequest spaceAddRequest, User loginUser) {
        // 1. 填充参数默认值
        Space space = new Space();
        BeanUtil.copyProperties(spaceAddRequest, space);
        if (StrUtil.isBlank(space.getSpaceName())) {
            space.setSpaceName("默认空间");
        }
        if (space.getSpaceLevel() == null) {
            space.setSpaceLevel(SpaceLevelEnum.COMMON.getValue());
        }
        if (space.getSpaceType() == null) {
            space.setSpaceType(SpaceTypeEnum.PRIVATE.getValue());
        }
        // 填充容量和大小
        spaceDomainService.fillSpaceBySpaceLevel(space);
        // 2. 校验参数
        space.validSpace(true);
        // 3. 校验权限，非管理员只能创建普通级别的空间
        Long userId = loginUser.getId();
        space.setUserId(userId);
        if (SpaceLevelEnum.COMMON.getValue() != space.getSpaceLevel() && !loginUser.isAdmin()) {
            throw new BusinessException(ErrorCode.NO_AUTH_ERROR, "无权限创建指定级别的空间");
        }
        // 4. 控制同一用户只能创建一个私有空间、以及一个团队空间
        String lock = String.valueOf(userId).intern();
        synchronized (lock) {
            Long newSpaceId = transactionTemplate.execute(status -> {
                // 判断是否已有空间
                boolean exists = spaceRepository.existsByUserIdAndType(userId, space.getSpaceType());
                // 如果已有空间，就不能再创建
                ThrowUtils.throwIf(exists, ErrorCode.OPERATION_ERROR, "每个用户每类空间只能创建一个");
                // 创建
                boolean result = spaceRepository.save(space);
                ThrowUtils.throwIf(!result, ErrorCode.OPERATION_ERROR, "保存空间到数据库失败");
                // 创建成功后，如果是团队空间，关联新增团队成员记录
                if (SpaceTypeEnum.TEAM.getValue() == space.getSpaceType()) {
                    SpaceUser spaceUser = new SpaceUser();
                    spaceUser.setSpaceId(space.getId());
                    spaceUser.setUserId(userId);
                    spaceUser.setSpaceRole(SpaceRoleEnum.ADMIN.getValue());
                    result = spaceUserRepository.save(spaceUser);
                    ThrowUtils.throwIf(!result, ErrorCode.OPERATION_ERROR, "创建团队成员记录失败");
                }
                return space.getId();
            });
            return Optional.ofNullable(newSpaceId).orElse(-1L);
        }
    }

    @Override
    public SpaceVO getSpaceVO(Space space, HttpServletRequest request) {
        // 对象转封装类
        SpaceVO spaceVO = SpaceVO.objToVo(space);
        // 关联查询用户信息
        Long userId = space.getUserId();
        if (userId != null && userId > 0) {
            User user = userApplicationService.getUserById(userId);
            UserVO userVO = userApplicationService.getUserVO(user);
            spaceVO.setUser(userVO);
        }
        return spaceVO;
    }

    @Override
    public Page<SpaceVO> getSpaceVOPage(Page<Space> spacePage, HttpServletRequest request) {
        List<Space> spaceList = spacePage.getRecords();
        Page<SpaceVO> spaceVOPage = new Page<>(spacePage.getCurrent(), spacePage.getSize(), spacePage.getTotal());
        if (CollUtil.isEmpty(spaceList)) {
            return spaceVOPage;
        }
        // 对象列表 => 封装对象列表
        List<SpaceVO> spaceVOList = spaceList.stream()
                .map(SpaceVO::objToVo)
                .collect(Collectors.toList());
        // 1. 关联查询用户信息
        Set<Long> userIdSet = spaceList.stream().map(Space::getUserId).collect(Collectors.toSet());
        Map<Long, List<User>> userIdUserListMap = userApplicationService.listByIds(userIdSet).stream()
                .collect(Collectors.groupingBy(User::getId));
        // 2. 填充信息
        spaceVOList.forEach(spaceVO -> {
            Long userId = spaceVO.getUserId();
            User user = null;
            if (userIdUserListMap.containsKey(userId)) {
                user = userIdUserListMap.get(userId).get(0);
            }
            spaceVO.setUser(userApplicationService.getUserVO(user));
        });
        spaceVOPage.setRecords(spaceVOList);
        return spaceVOPage;
    }

    @Override
    public Page<Space> pageSpaces(SpaceQueryRequest spaceQueryRequest) {
        SpaceQuery query = new SpaceQuery();
        if (spaceQueryRequest != null) {
            BeanUtil.copyProperties(spaceQueryRequest, query);
        }
        long current = spaceQueryRequest == null ? 1 : spaceQueryRequest.getCurrent();
        long size = spaceQueryRequest == null ? 10 : spaceQueryRequest.getPageSize();
        return spaceRepository.page(new Page<>(current, size), query);
    }

    @Override
    public Space getSpaceById(long id) {
        return spaceRepository.getById(id);
    }

    @Override
    public boolean updateSpace(Space space) {
        return spaceRepository.updateById(space);
    }

    @Override
    public boolean removeSpaceById(long id) {
        return spaceRepository.removeById(id);
    }

    @Override
    public List<Space> listSpacesByIds(Collection<Long> ids) {
        return spaceRepository.listByIds(ids);
    }

    @Override
    public void fillSpaceBySpaceLevel(Space space) {
        spaceDomainService.fillSpaceBySpaceLevel(space);
    }

    @Override
    public void checkSpaceAuth(User loginUser, Space space) {
        spaceDomainService.checkSpaceAuth(loginUser, space);
    }
}
