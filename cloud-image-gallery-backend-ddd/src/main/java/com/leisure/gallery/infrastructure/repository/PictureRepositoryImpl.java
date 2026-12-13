package com.leisure.gallery.infrastructure.repository;

import cn.hutool.core.bean.BeanUtil;
import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.util.ObjUtil;
import cn.hutool.core.util.StrUtil;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.leisure.gallery.domain.picture.entity.Picture;
import com.leisure.gallery.domain.picture.repository.PictureRepository;
import com.leisure.gallery.domain.picture.valueobject.PictureCategoryStat;
import com.leisure.gallery.domain.picture.valueobject.PicturePeriodStat;
import com.leisure.gallery.domain.picture.valueobject.PictureQuery;
import com.leisure.gallery.infrastructure.mapper.PictureMapper;
import com.leisure.gallery.infrastructure.persistence.dataobject.PictureDO;
import com.leisure.gallery.shared.utils.SqlSortUtils;
import org.springframework.stereotype.Repository;

import javax.annotation.Resource;
import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

/**
 * 图片仓储实现：负责领域实体与 DO 的转换，以及查询条件到 SQL 的落地
 */
@Repository
public class PictureRepositoryImpl implements PictureRepository {

    @Resource
    private PictureMapper pictureMapper;

    @Override
    public Picture getById(long id) {
        return toEntity(pictureMapper.selectById(id));
    }

    @Override
    public boolean save(Picture picture) {
        PictureDO pictureDO = toDO(picture);
        boolean result = pictureMapper.insert(pictureDO) > 0;
        picture.setId(pictureDO.getId());
        return result;
    }

    @Override
    public boolean updateById(Picture picture) {
        return pictureMapper.updateById(toDO(picture)) > 0;
    }

    @Override
    public boolean saveOrUpdate(Picture picture) {
        if (picture.getId() == null) {
            return save(picture);
        }
        return updateById(picture);
    }

    @Override
    public boolean removeById(long id) {
        return pictureMapper.deleteById(id) > 0;
    }

    @Override
    public boolean updateBatchById(List<Picture> pictureList) {
        if (CollUtil.isEmpty(pictureList)) {
            return false;
        }
        // 逐条更新；某条记录字段未变化时影响行数可能为 0，这里以"执行无异常"作为成功标准
        for (Picture picture : pictureList) {
            pictureMapper.updateById(toDO(picture));
        }
        return true;
    }

    @Override
    public long countByUrl(String url) {
        QueryWrapper<PictureDO> queryWrapper = new QueryWrapper<>();
        queryWrapper.eq("url", url);
        return pictureMapper.selectCount(queryWrapper);
    }

    @Override
    public List<Picture> listBySpaceIdWithColor(Long spaceId) {
        QueryWrapper<PictureDO> queryWrapper = new QueryWrapper<>();
        queryWrapper.eq("spaceId", spaceId).isNotNull("picColor");
        return toEntityList(pictureMapper.selectList(queryWrapper));
    }

    @Override
    public List<Picture> listByIdsInSpace(List<Long> pictureIdList, Long spaceId) {
        QueryWrapper<PictureDO> queryWrapper = new QueryWrapper<>();
        queryWrapper.select("id", "spaceId")
                .eq("spaceId", spaceId)
                .in("id", pictureIdList);
        return toEntityList(pictureMapper.selectList(queryWrapper));
    }

    @Override
    public Page<Picture> page(Page<Picture> page, PictureQuery query) {
        Page<PictureDO> doPage = new Page<>(page.getCurrent(), page.getSize(), page.getTotal());
        pictureMapper.selectPage(doPage, buildQueryWrapper(query));
        Page<Picture> result = new Page<>(doPage.getCurrent(), doPage.getSize(), doPage.getTotal());
        result.setRecords(toEntityList(doPage.getRecords()));
        return result;
    }

    @Override
    public long sumPicSize(PictureQuery query) {
        QueryWrapper<PictureDO> queryWrapper = new QueryWrapper<>();
        queryWrapper.select("picSize");
        applyQuery(queryWrapper, query);
        return pictureMapper.selectObjs(queryWrapper).stream()
                .filter(Objects::nonNull)
                .mapToLong(obj -> ((Number) obj).longValue())
                .sum();
    }

    @Override
    public long count(PictureQuery query) {
        QueryWrapper<PictureDO> queryWrapper = new QueryWrapper<>();
        applyQuery(queryWrapper, query);
        return pictureMapper.selectCount(queryWrapper);
    }

    @Override
    public List<PictureCategoryStat> listCategoryStats(PictureQuery query) {
        QueryWrapper<PictureDO> queryWrapper = new QueryWrapper<>();
        applyQuery(queryWrapper, query);
        queryWrapper.select("category", "count(*) as count", "sum(picSize) as totalSize")
                .groupBy("category");
        return pictureMapper.selectMaps(queryWrapper).stream()
                .map(result -> new PictureCategoryStat(
                        (String) result.get("category"),
                        ((Number) result.get("count")).longValue(),
                        result.get("totalSize") == null ? 0L : ((Number) result.get("totalSize")).longValue()))
                .collect(Collectors.toList());
    }

    @Override
    public List<String> listTagsJson(PictureQuery query) {
        QueryWrapper<PictureDO> queryWrapper = new QueryWrapper<>();
        applyQuery(queryWrapper, query);
        queryWrapper.select("tags");
        return pictureMapper.selectObjs(queryWrapper).stream()
                .filter(Objects::nonNull)
                .map(Object::toString)
                .collect(Collectors.toList());
    }

    @Override
    public List<Long> listPicSizes(PictureQuery query) {
        QueryWrapper<PictureDO> queryWrapper = new QueryWrapper<>();
        applyQuery(queryWrapper, query);
        queryWrapper.select("picSize");
        return pictureMapper.selectObjs(queryWrapper).stream()
                .filter(Objects::nonNull)
                .map(obj -> ((Number) obj).longValue())
                .collect(Collectors.toList());
    }

    @Override
    public List<PicturePeriodStat> listUserUploadStats(PictureQuery query, Long userId, String timeDimension) {
        QueryWrapper<PictureDO> queryWrapper = new QueryWrapper<>();
        applyQuery(queryWrapper, query);
        queryWrapper.eq(ObjUtil.isNotNull(userId), "userId", userId);
        switch (timeDimension) {
            case "day":
                queryWrapper.select("DATE_FORMAT(createTime, '%Y-%m-%d') as period", "count(*) as count");
                break;
            case "week":
                queryWrapper.select("YEARWEEK(createTime) as period", "count(*) as count");
                break;
            case "month":
                queryWrapper.select("DATE_FORMAT(createTime, '%Y-%m') as period", "count(*) as count");
                break;
            default:
                throw new com.leisure.gallery.infrastructure.exception.BusinessException(
                        com.leisure.gallery.infrastructure.exception.ErrorCode.PARAMS_ERROR, "不支持的时间维度");
        }
        queryWrapper.groupBy("period").orderByAsc("period");
        List<Map<String, Object>> queryResult = pictureMapper.selectMaps(queryWrapper);
        return queryResult.stream()
                .map(result -> new PicturePeriodStat(
                        String.valueOf(result.get("period")),
                        ((Number) result.get("count")).longValue()))
                .collect(Collectors.toList());
    }

    /**
     * 构建通用查询条件
     */
    private QueryWrapper<PictureDO> buildQueryWrapper(PictureQuery query) {
        QueryWrapper<PictureDO> queryWrapper = new QueryWrapper<>();
        applyQuery(queryWrapper, query);
        // 排序（仅允许白名单字段，防止 SQL 注入）
        if (query != null) {
            String safeSortField = SqlSortUtils.validateSortField(query.getSortField(), SqlSortUtils.PICTURE_SORT_FIELDS);
            queryWrapper.orderBy(safeSortField != null, SqlSortUtils.isAscend(query.getSortOrder()), safeSortField);
        }
        return queryWrapper;
    }

    /**
     * 应用查询条件（普通分页与空间分析共用）
     */
    private void applyQuery(QueryWrapper<PictureDO> queryWrapper, PictureQuery query) {
        if (query == null) {
            return;
        }
        queryWrapper.eq(ObjUtil.isNotEmpty(query.getId()), "id", query.getId());
        queryWrapper.eq(ObjUtil.isNotEmpty(query.getUserId()), "userId", query.getUserId());
        queryWrapper.like(StrUtil.isNotBlank(query.getName()), "name", query.getName());
        queryWrapper.like(StrUtil.isNotBlank(query.getIntroduction()), "introduction", query.getIntroduction());
        queryWrapper.like(StrUtil.isNotBlank(query.getPicFormat()), "picFormat", query.getPicFormat());
        queryWrapper.like(StrUtil.isNotBlank(query.getReviewMessage()), "reviewMessage", query.getReviewMessage());
        queryWrapper.eq(StrUtil.isNotBlank(query.getCategory()), "category", query.getCategory());
        queryWrapper.eq(ObjUtil.isNotEmpty(query.getPicWidth()), "picWidth", query.getPicWidth());
        queryWrapper.eq(ObjUtil.isNotEmpty(query.getPicHeight()), "picHeight", query.getPicHeight());
        queryWrapper.eq(ObjUtil.isNotEmpty(query.getPicSize()), "picSize", query.getPicSize());
        queryWrapper.eq(ObjUtil.isNotEmpty(query.getPicScale()), "picScale", query.getPicScale());
        queryWrapper.eq(ObjUtil.isNotEmpty(query.getReviewStatus()), "reviewStatus", query.getReviewStatus());
        queryWrapper.eq(ObjUtil.isNotEmpty(query.getReviewerId()), "reviewerId", query.getReviewerId());
        Date startEditTime = query.getStartEditTime();
        Date endEditTime = query.getEndEditTime();
        queryWrapper.ge(ObjUtil.isNotEmpty(startEditTime), "editTime", startEditTime);
        queryWrapper.lt(ObjUtil.isNotEmpty(endEditTime), "editTime", endEditTime);
        // 多字段模糊搜索
        if (StrUtil.isNotBlank(query.getSearchText())) {
            queryWrapper.and(qw -> qw.like("name", query.getSearchText())
                    .or()
                    .like("introduction", query.getSearchText()));
        }
        // 标签 JSON 数组查询
        if (CollUtil.isNotEmpty(query.getTags())) {
            for (String tag : query.getTags()) {
                queryWrapper.like("tags", "\"" + tag + "\"");
            }
        }
        // 查询范围：公共图库 / 指定空间 / 全部空间
        if (query.isQueryPublic() || query.isNullSpaceId()) {
            queryWrapper.isNull("spaceId");
        } else if (!query.isQueryAll() && ObjUtil.isNotEmpty(query.getSpaceId())) {
            queryWrapper.eq("spaceId", query.getSpaceId());
        }
    }

    private Picture toEntity(PictureDO pictureDO) {
        if (pictureDO == null) {
            return null;
        }
        Picture picture = new Picture();
        BeanUtil.copyProperties(pictureDO, picture);
        return picture;
    }

    private List<Picture> toEntityList(List<PictureDO> pictureDOList) {
        if (CollUtil.isEmpty(pictureDOList)) {
            return new java.util.ArrayList<>();
        }
        return pictureDOList.stream().map(this::toEntity).collect(Collectors.toList());
    }

    private PictureDO toDO(Picture picture) {
        if (picture == null) {
            return null;
        }
        PictureDO pictureDO = new PictureDO();
        BeanUtil.copyProperties(picture, pictureDO);
        return pictureDO;
    }
}
