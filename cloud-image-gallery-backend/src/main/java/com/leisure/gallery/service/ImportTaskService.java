package com.leisure.gallery.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.leisure.gallery.model.dto.imptask.ImportTaskSubmitRequest;
import com.leisure.gallery.model.entity.ImportTask;
import com.leisure.gallery.model.entity.User;

/**
 * @author leisure
 * @description 针对表【import_task(批量导入任务)】的数据库操作Service
 */
public interface ImportTaskService extends IService<ImportTask> {

    /**
     * 提交批量导入任务，创建任务记录后立即返回任务 id，实际抓取在线程池中异步执行
     *
     * @param request   提交请求
     * @param loginUser 登录用户
     * @return 任务 id
     */
    Long submit(ImportTaskSubmitRequest request, User loginUser);

    /**
     * 查询任务进度（仅任务提交人或管理员可查看）
     *
     * @param taskId    任务 id
     * @param loginUser 登录用户
     * @return 任务
     */
    ImportTask getTaskForUser(Long taskId, User loginUser);
}
