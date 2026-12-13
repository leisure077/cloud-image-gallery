package com.leisure.gallery.mapper;

import com.leisure.gallery.model.entity.Space;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Update;

/**
* @author leisure
* @description 针对表【space(空间)】的数据库操作Mapper
* @createDate 2024-12-18 19:53:34
* @Entity com.leisure.gallery.model.entity.Space
*/
public interface SpaceMapper extends BaseMapper<Space> {

    /**
     * 额度预留：CAS 条件更新，仅当剩余大小和剩余条数都足够时才占用额度
     *
     * @param spaceId  空间 id
     * @param addSize  本次要占用的图片大小（重传时为与旧图大小的差额，可为负数）
     * @param addCount 本次要占用的图片条数（新增为 1，重传为 0）
     * @return 影响行数：1 表示预留成功，0 表示额度不足
     */
    @Update("UPDATE space SET totalSize = totalSize + #{addSize}, totalCount = totalCount + #{addCount} "
            + "WHERE id = #{spaceId} AND totalSize + #{addSize} <= maxSize AND totalCount + #{addCount} <= maxCount")
    int reserveQuota(@Param("spaceId") Long spaceId, @Param("addSize") long addSize, @Param("addCount") long addCount);
}




