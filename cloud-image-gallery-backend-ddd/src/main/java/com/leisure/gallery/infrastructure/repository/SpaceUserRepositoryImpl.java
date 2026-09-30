package com.leisure.gallery.infrastructure.repository;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.leisure.gallery.domain.space.entity.SpaceUser;
import com.leisure.gallery.domain.space.repository.SpaceUserRepository;
import com.leisure.gallery.infrastructure.mapper.SpaceUserMapper;
import org.springframework.stereotype.Service;

/**
 * 空间用户仓储实现
 */
@Service
public class SpaceUserRepositoryImpl extends ServiceImpl<SpaceUserMapper, SpaceUser> implements SpaceUserRepository {
}