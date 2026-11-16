package com.leisure.gallery.controller;

import com.leisure.gallery.annotation.AuthCheck;
import com.leisure.gallery.common.BaseResponse;
import com.leisure.gallery.common.ResultUtils;
import com.leisure.gallery.constant.UserConstant;
import com.leisure.gallery.exception.ErrorCode;
import com.leisure.gallery.exception.ThrowUtils;
import com.leisure.gallery.model.dto.imptask.ImportTaskSubmitRequest;
import com.leisure.gallery.model.entity.ImportTask;
import com.leisure.gallery.model.entity.User;
import com.leisure.gallery.service.ImportTaskService;
import com.leisure.gallery.service.UserService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import javax.annotation.Resource;
import javax.servlet.http.HttpServletRequest;

/**
 * 批量导入任务接口
 *
 * @author leisure
 */
@Slf4j
@RestController
@RequestMapping("/import/task")
public class ImportTaskController {

    @Resource
    private ImportTaskService importTaskService;

    @Resource
    private UserService userService;

    /**
     * 提交批量导入任务（关键词抓取 / URL 列表导入），立即返回 taskId
     */
    @PostMapping("/submit")
    @AuthCheck(mustRole = UserConstant.ADMIN_ROLE)
    public BaseResponse<Long> submitImportTask(@RequestBody ImportTaskSubmitRequest importTaskSubmitRequest,
                                               HttpServletRequest request) {
        ThrowUtils.throwIf(importTaskSubmitRequest == null, ErrorCode.PARAMS_ERROR);
        User loginUser = userService.getLoginUser(request);
        Long taskId = importTaskService.submit(importTaskSubmitRequest, loginUser);
        return ResultUtils.success(taskId);
    }

    /**
     * 查询任务进度（前端轮询）
     */
    @GetMapping("/get")
    public BaseResponse<ImportTask> getImportTask(@RequestParam("taskId") long taskId,
                                                  HttpServletRequest request) {
        User loginUser = userService.getLoginUser(request);
        ImportTask importTask = importTaskService.getTaskForUser(taskId, loginUser);
        return ResultUtils.success(importTask);
    }
}
