package com.leisure.gallery.application.service.impl;

import cn.hutool.core.util.NumberUtil;
import cn.hutool.core.util.ObjUtil;
import cn.hutool.json.JSONUtil;
import com.leisure.gallery.application.service.SpaceAnalyzeApplicationService;
import com.leisure.gallery.application.service.SpaceApplicationService;
import com.leisure.gallery.domain.picture.repository.PictureRepository;
import com.leisure.gallery.domain.picture.valueobject.PictureCategoryStat;
import com.leisure.gallery.domain.picture.valueobject.PicturePeriodStat;
import com.leisure.gallery.domain.picture.valueobject.PictureQuery;
import com.leisure.gallery.domain.space.entity.Space;
import com.leisure.gallery.domain.space.repository.SpaceRepository;
import com.leisure.gallery.domain.user.entity.User;
import com.leisure.gallery.infrastructure.exception.BusinessException;
import com.leisure.gallery.infrastructure.exception.ErrorCode;
import com.leisure.gallery.infrastructure.exception.ThrowUtils;
import com.leisure.gallery.interfaces.dto.space.analyze.SpaceAnalyzeRequest;
import com.leisure.gallery.interfaces.dto.space.analyze.SpaceCategoryAnalyzeRequest;
import com.leisure.gallery.interfaces.dto.space.analyze.SpaceRankAnalyzeRequest;
import com.leisure.gallery.interfaces.dto.space.analyze.SpaceSizeAnalyzeRequest;
import com.leisure.gallery.interfaces.dto.space.analyze.SpaceTagAnalyzeRequest;
import com.leisure.gallery.interfaces.dto.space.analyze.SpaceUsageAnalyzeRequest;
import com.leisure.gallery.interfaces.dto.space.analyze.SpaceUserAnalyzeRequest;
import com.leisure.gallery.interfaces.vo.space.analyze.SpaceCategoryAnalyzeResponse;
import com.leisure.gallery.interfaces.vo.space.analyze.SpaceSizeAnalyzeResponse;
import com.leisure.gallery.interfaces.vo.space.analyze.SpaceTagAnalyzeResponse;
import com.leisure.gallery.interfaces.vo.space.analyze.SpaceUsageAnalyzeResponse;
import com.leisure.gallery.interfaces.vo.space.analyze.SpaceUserAnalyzeResponse;
import org.springframework.stereotype.Service;

import javax.annotation.Resource;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 空间分析应用服务实现
 * <p>
 * 分析类查询属于读模型场景，通过仓储暴露的统计方法完成，不直接触碰 Mapper
 */
@Service
public class SpaceAnalyzeApplicationServiceImpl implements SpaceAnalyzeApplicationService {

    @Resource
    private SpaceApplicationService spaceApplicationService;

    @Resource
    private SpaceRepository spaceRepository;

    @Resource
    private PictureRepository pictureRepository;

    @Override
    public SpaceUsageAnalyzeResponse getSpaceUsageAnalyze(SpaceUsageAnalyzeRequest spaceUsageAnalyzeRequest, User loginUser) {
        // 全空间或公共图库，需要从 Picture 表查询
        if (spaceUsageAnalyzeRequest.isQueryAll() || spaceUsageAnalyzeRequest.isQueryPublic()) {
            // 权限校验，仅管理员可以访问
            checkSpaceAnalyzeAuth(spaceUsageAnalyzeRequest, loginUser);
            // 统计图库的使用空间
            PictureQuery query = toPictureQuery(spaceUsageAnalyzeRequest);
            long usedSize = pictureRepository.sumPicSize(query);
            long usedCount = pictureRepository.count(query);
            // 封装返回结果
            SpaceUsageAnalyzeResponse spaceUsageAnalyzeResponse = new SpaceUsageAnalyzeResponse();
            spaceUsageAnalyzeResponse.setUsedSize(usedSize);
            spaceUsageAnalyzeResponse.setUsedCount(usedCount);
            // 公共图库（或者全部空间）无数量和容量限制、也没有比例
            spaceUsageAnalyzeResponse.setMaxSize(null);
            spaceUsageAnalyzeResponse.setSizeUsageRatio(null);
            spaceUsageAnalyzeResponse.setMaxCount(null);
            spaceUsageAnalyzeResponse.setCountUsageRatio(null);
            return spaceUsageAnalyzeResponse;
        } else {
            // 特定空间可以直接从 Space 表查询
            Long spaceId = spaceUsageAnalyzeRequest.getSpaceId();
            ThrowUtils.throwIf(spaceId == null || spaceId <= 0, ErrorCode.PARAMS_ERROR);
            // 获取空间信息
            Space space = spaceApplicationService.getSpaceById(spaceId);
            ThrowUtils.throwIf(space == null, ErrorCode.NOT_FOUND_ERROR, "空间不存在");
            // 权限校验
            checkSpaceAnalyzeAuth(spaceUsageAnalyzeRequest, loginUser);
            // 封装返回结果
            SpaceUsageAnalyzeResponse spaceUsageAnalyzeResponse = new SpaceUsageAnalyzeResponse();
            spaceUsageAnalyzeResponse.setUsedSize(space.getTotalSize());
            spaceUsageAnalyzeResponse.setUsedCount(space.getTotalCount());
            spaceUsageAnalyzeResponse.setMaxSize(space.getMaxSize());
            spaceUsageAnalyzeResponse.setMaxCount(space.getMaxCount());
            // 计算比例（避免除零）
            double sizeUsageRatio = space.getMaxSize() == 0 ? 0
                    : NumberUtil.round(space.getTotalSize() * 100.0 / space.getMaxSize(), 2).doubleValue();
            double countUsageRatio = space.getMaxCount() == 0 ? 0
                    : NumberUtil.round(space.getTotalCount() * 100.0 / space.getMaxCount(), 2).doubleValue();
            spaceUsageAnalyzeResponse.setSizeUsageRatio(sizeUsageRatio);
            spaceUsageAnalyzeResponse.setCountUsageRatio(countUsageRatio);
            return spaceUsageAnalyzeResponse;
        }
    }

    @Override
    public List<SpaceCategoryAnalyzeResponse> getSpaceCategoryAnalyze(SpaceCategoryAnalyzeRequest spaceCategoryAnalyzeRequest, User loginUser) {
        ThrowUtils.throwIf(spaceCategoryAnalyzeRequest == null, ErrorCode.PARAMS_ERROR);
        // 检查权限
        checkSpaceAnalyzeAuth(spaceCategoryAnalyzeRequest, loginUser);
        List<PictureCategoryStat> statList = pictureRepository.listCategoryStats(toPictureQuery(spaceCategoryAnalyzeRequest));
        return statList.stream()
                .map(stat -> new SpaceCategoryAnalyzeResponse(stat.getCategory(), stat.getCount(), stat.getTotalSize()))
                .collect(Collectors.toList());
    }

    @Override
    public List<SpaceTagAnalyzeResponse> getSpaceTagAnalyze(SpaceTagAnalyzeRequest spaceTagAnalyzeRequest, User loginUser) {
        ThrowUtils.throwIf(spaceTagAnalyzeRequest == null, ErrorCode.PARAMS_ERROR);
        // 检查权限
        checkSpaceAnalyzeAuth(spaceTagAnalyzeRequest, loginUser);
        // 查询所有符合条件的标签
        List<String> tagsJsonList = pictureRepository.listTagsJson(toPictureQuery(spaceTagAnalyzeRequest));
        // 解析标签并统计
        Map<String, Long> tagCountMap = tagsJsonList.stream()
                .flatMap(tagsJson -> JSONUtil.toList(tagsJson, String.class).stream())
                .collect(Collectors.groupingBy(tag -> tag, Collectors.counting()));
        // 转换为响应对象，按照使用次数进行排序
        return tagCountMap.entrySet().stream()
                .sorted((e1, e2) -> Long.compare(e2.getValue(), e1.getValue()))
                .map(entry -> new SpaceTagAnalyzeResponse(entry.getKey(), entry.getValue()))
                .collect(Collectors.toList());
    }

    @Override
    public List<SpaceSizeAnalyzeResponse> getSpaceSizeAnalyze(SpaceSizeAnalyzeRequest spaceSizeAnalyzeRequest, User loginUser) {
        ThrowUtils.throwIf(spaceSizeAnalyzeRequest == null, ErrorCode.PARAMS_ERROR);
        // 检查权限
        checkSpaceAnalyzeAuth(spaceSizeAnalyzeRequest, loginUser);
        // 查询所有符合条件的图片大小
        List<Long> picSizeList = pictureRepository.listPicSizes(toPictureQuery(spaceSizeAnalyzeRequest));
        // 定义分段范围，注意使用有序的 Map
        Map<String, Long> sizeRanges = new LinkedHashMap<>();
        sizeRanges.put("<100KB", picSizeList.stream().filter(size -> size < 100 * 1024).count());
        sizeRanges.put("100KB-500KB", picSizeList.stream().filter(size -> size >= 100 * 1024 && size < 500 * 1024).count());
        sizeRanges.put("500KB-1MB", picSizeList.stream().filter(size -> size >= 500 * 1024 && size < 1 * 1024 * 1024).count());
        sizeRanges.put(">1MB", picSizeList.stream().filter(size -> size >= 1 * 1024 * 1024).count());
        // 转换为响应对象
        return sizeRanges.entrySet().stream()
                .map(entry -> new SpaceSizeAnalyzeResponse(entry.getKey(), entry.getValue()))
                .collect(Collectors.toList());
    }

    @Override
    public List<SpaceUserAnalyzeResponse> getSpaceUserAnalyze(SpaceUserAnalyzeRequest spaceUserAnalyzeRequest, User loginUser) {
        ThrowUtils.throwIf(spaceUserAnalyzeRequest == null, ErrorCode.PARAMS_ERROR);
        // 检查权限
        checkSpaceAnalyzeAuth(spaceUserAnalyzeRequest, loginUser);
        List<PicturePeriodStat> statList = pictureRepository.listUserUploadStats(
                toPictureQuery(spaceUserAnalyzeRequest),
                spaceUserAnalyzeRequest.getUserId(),
                spaceUserAnalyzeRequest.getTimeDimension());
        return statList.stream()
                .map(stat -> new SpaceUserAnalyzeResponse(stat.getPeriod(), stat.getCount()))
                .collect(Collectors.toList());
    }

    @Override
    public List<Space> getSpaceRankAnalyze(SpaceRankAnalyzeRequest spaceRankAnalyzeRequest, User loginUser) {
        ThrowUtils.throwIf(spaceRankAnalyzeRequest == null, ErrorCode.PARAMS_ERROR);
        // 检查权限，仅管理员可以查看
        ThrowUtils.throwIf(!loginUser.isAdmin(), ErrorCode.NO_AUTH_ERROR);
        Integer topN = spaceRankAnalyzeRequest.getTopN();
        ThrowUtils.throwIf(topN == null || topN <= 0 || topN > 100, ErrorCode.PARAMS_ERROR, "topN 必须在 1 ~ 100 之间");
        return spaceRepository.listTopByTotalSize(topN);
    }

    /**
     * 将分析请求转换为图片查询对象
     */
    private PictureQuery toPictureQuery(SpaceAnalyzeRequest spaceAnalyzeRequest) {
        PictureQuery query = new PictureQuery();
        query.setSpaceId(spaceAnalyzeRequest.getSpaceId());
        query.setQueryPublic(spaceAnalyzeRequest.isQueryPublic());
        query.setQueryAll(spaceAnalyzeRequest.isQueryAll());
        return query;
    }

    /**
     * 校验空间分析权限
     */
    private void checkSpaceAnalyzeAuth(SpaceAnalyzeRequest spaceAnalyzeRequest, User loginUser) {
        boolean queryPublic = spaceAnalyzeRequest.isQueryPublic();
        boolean queryAll = spaceAnalyzeRequest.isQueryAll();
        // 全空间分析或者公共图库权限校验：仅管理员可访问
        if (queryAll || queryPublic) {
            ThrowUtils.throwIf(!loginUser.isAdmin(), ErrorCode.NO_AUTH_ERROR);
        } else {
            // 分析特定空间，仅本人或管理员可以访问
            Long spaceId = spaceAnalyzeRequest.getSpaceId();
            ThrowUtils.throwIf(spaceId == null, ErrorCode.PARAMS_ERROR);
            Space space = spaceApplicationService.getSpaceById(spaceId);
            ThrowUtils.throwIf(space == null, ErrorCode.NOT_FOUND_ERROR, "空间不存在");
            spaceApplicationService.checkSpaceAuth(loginUser, space);
        }
    }
}
