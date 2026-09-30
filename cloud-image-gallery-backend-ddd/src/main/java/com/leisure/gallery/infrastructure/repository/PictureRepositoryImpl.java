package com.leisure.gallery.infrastructure.repository;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.leisure.gallery.domain.picture.entity.Picture;
import com.leisure.gallery.domain.picture.repository.PictureRepository;
import com.leisure.gallery.infrastructure.mapper.PictureMapper;
import org.springframework.stereotype.Service;

/**
 * 图片仓储实现
 */
@Service
public class PictureRepositoryImpl extends ServiceImpl<PictureMapper, Picture> implements PictureRepository {
}