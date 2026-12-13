package com.leisure.gallery.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.leisure.gallery.model.entity.ImportTask;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.time.LocalDateTime;
import java.util.List;

/**
 * @author leisure
 * @description 针对表【import_task(批量导入任务)】的数据库操作Mapper
 * @Entity com.leisure.gallery.model.entity.ImportTask
 */
public interface ImportTaskMapper extends BaseMapper<ImportTask> {

    /**
     * 查询所有处于 RUNNING 状态的任务（服务启动时兜底使用）
     *
     * @return RUNNING 状态的任务列表
     */
    @Select("SELECT * FROM import_task WHERE status = 'RUNNING' AND isDelete = 0")
    List<ImportTask> selectRunningTasks();

    /**
     * 超时回收：将更新时间早于阈值且仍为 RUNNING 的任务统一置为 FAILED
     *
     * @param threshold 超时阈值，updateTime 早于该时间的任务视为超时
     * @return 被回收的任务数量
     */
    @Update("UPDATE import_task SET status = 'FAILED', errorMessage = '任务执行超时', finishTime = NOW(), updateTime = NOW() "
            + "WHERE status = 'RUNNING' AND updateTime < #{threshold} AND isDelete = 0")
    int timeoutRunningTasks(@Param("threshold") LocalDateTime threshold);
}
