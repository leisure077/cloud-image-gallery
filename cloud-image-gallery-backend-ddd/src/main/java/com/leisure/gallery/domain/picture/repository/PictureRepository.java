package com.leisure.gallery.domain.picture.repository;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.leisure.gallery.domain.picture.entity.Picture;
import com.leisure.gallery.domain.picture.valueobject.PictureCategoryStat;
import com.leisure.gallery.domain.picture.valueobject.PicturePeriodStat;
import com.leisure.gallery.domain.picture.valueobject.PictureQuery;

import java.util.List;

/**
 * 图片仓储（领域视角，仅暴露业务需要的方法）
 */
public interface PictureRepository {

    Picture getById(long id);

    boolean save(Picture picture);

    boolean updateById(Picture picture);

    boolean saveOrUpdate(Picture picture);

    boolean removeById(long id);

    boolean updateBatchById(List<Picture> pictureList);

    /**
     * 统计使用同一图片地址的记录数（用于判断对象存储文件是否仍被引用）
     */
    long countByUrl(String url);

    /**
     * 查询空间下所有已提取主色调的图片
     */
    List<Picture> listBySpaceIdWithColor(Long spaceId);

    /**
     * 查询指定空间下指定 id 的图片（仅返回 id 与 spaceId）
     */
    List<Picture> listByIdsInSpace(List<Long> pictureIdList, Long spaceId);

    Page<Picture> page(Page<Picture> page, PictureQuery query);

    /**
     * 统计图片体积总和
     */
    long sumPicSize(PictureQuery query);

    /**
     * 统计图片条数
     */
    long count(PictureQuery query);

    /**
     * 按分类统计图片数量与体积
     */
    List<PictureCategoryStat> listCategoryStats(PictureQuery query);

    /**
     * 查询图片标签 JSON 原文（由上层解析并聚合）
     */
    List<String> listTagsJson(PictureQuery query);

    /**
     * 查询图片体积列表
     */
    List<Long> listPicSizes(PictureQuery query);

    /**
     * 按时间维度统计用户上传行为
     *
     * @param query         查询范围
     * @param userId        用户 id，为空表示统计全部用户
     * @param timeDimension day / week / month
     */
    List<PicturePeriodStat> listUserUploadStats(PictureQuery query, Long userId, String timeDimension);
}
