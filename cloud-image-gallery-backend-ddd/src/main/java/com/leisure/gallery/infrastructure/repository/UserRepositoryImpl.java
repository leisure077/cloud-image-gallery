package com.leisure.gallery.infrastructure.repository;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.leisure.gallery.domain.user.entity.User;
import com.leisure.gallery.domain.user.repository.UserRepository;
import com.leisure.gallery.infrastructure.mapper.UserMapper;
import org.springframework.stereotype.Service;

/**
 * 用户仓储实现
 */
@Service
public class UserRepositoryImpl extends ServiceImpl<UserMapper, User> implements UserRepository {
}