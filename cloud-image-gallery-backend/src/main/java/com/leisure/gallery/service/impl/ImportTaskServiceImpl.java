package com.leisure.gallery.service.impl;

import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.util.ObjUtil;
import cn.hutool.core.util.StrUtil;
import cn.hutool.core.util.URLUtil;
import cn.hutool.json.JSONUtil;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.leisure.gallery.config.ImportTaskExecutorConfig;
import com.leisure.gallery.exception.BusinessException;
import com.leisure.gallery.exception.ErrorCode;
import com.leisure.gallery.exception.ThrowUtils;
import com.leisure.gallery.mapper.ImportTaskMapper;
import com.leisure.gallery.model.dto.imptask.ImportTaskSubmitRequest;
import com.leisure.gallery.model.dto.picture.PictureUploadRequest;
import com.leisure.gallery.model.entity.ImportTask;
import com.leisure.gallery.model.entity.User;
import com.leisure.gallery.model.enums.ImportTaskStatusEnum;
import com.leisure.gallery.model.enums.ImportTaskTypeEnum;
import com.leisure.gallery.service.ImportTaskService;
import com.leisure.gallery.service.PictureService;
import com.leisure.gallery.service.UserService;
import lombok.extern.slf4j.Slf4j;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import org.jsoup.select.Elements;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
import org.springframework.stereotype.Service;

import javax.annotation.PostConstruct;
import javax.annotation.Resource;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Date;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.RejectedExecutionException;

/**
 * 批量导入任务服务实现
 *
 * @author leisure
 */
@Slf4j
@Service
public class ImportTaskServiceImpl extends ServiceImpl<ImportTaskMapper, ImportTask>
        implements ImportTaskService {

    /**
     * 单次任务最多导入的图片数量
     */
    private static final int MAX_IMPORT_COUNT = 30;

    private static final int SCRAPE_TIMEOUT_MS = 10_000;

    private static final String SCRAPE_USER_AGENT =
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0 Safari/537.36";

    /**
     * 错误信息落库时的最大长度
     */
    private static final int MAX_ERROR_MESSAGE_LENGTH = 1000;

    /**
     * RUNNING 任务超时阈值（分钟），超过该时间未更新视为执行卡死
     */
    private static final long RUNNING_TIMEOUT_MINUTES = 30L;

    private static final String STARTUP_INTERRUPT_MESSAGE = "服务重启，任务中断";

    @Resource
    private PictureService pictureService;

    @Resource
    private UserService userService;

    @Resource(name = ImportTaskExecutorConfig.IMPORT_TASK_EXECUTOR)
    private ThreadPoolTaskExecutor importTaskExecutor;

    @Override
    public Long submit(ImportTaskSubmitRequest request, User loginUser) {
        ThrowUtils.throwIf(loginUser == null, ErrorCode.NO_AUTH_ERROR);
        ThrowUtils.throwIf(request == null, ErrorCode.PARAMS_ERROR);

        ImportTaskTypeEnum taskType = ImportTaskTypeEnum.getEnumByValue(request.getTaskType());
        if (taskType == null) {
            taskType = ImportTaskTypeEnum.SCRAPE;
        }
        // 归一化任务参数，后续异步执行只依赖这份快照
        ImportTaskSubmitRequest executeRequest = new ImportTaskSubmitRequest();
        executeRequest.setTaskType(taskType.getValue());
        int totalCount;
        if (taskType == ImportTaskTypeEnum.URL_LIST) {
            List<String> urls = normalizeUrls(request.getUrls());
            ThrowUtils.throwIf(urls.isEmpty(), ErrorCode.PARAMS_ERROR, "URL 列表不能为空");
            ThrowUtils.throwIf(urls.size() > MAX_IMPORT_COUNT, ErrorCode.PARAMS_ERROR,
                    "单次最多导入 " + MAX_IMPORT_COUNT + " 个 URL");
            executeRequest.setUrls(urls);
            totalCount = urls.size();
            executeRequest.setNamePrefix(StrUtil.blankToDefault(request.getNamePrefix(), "导入图片"));
        } else {
            String searchText = StrUtil.trim(request.getSearchText());
            ThrowUtils.throwIf(StrUtil.isBlank(searchText), ErrorCode.PARAMS_ERROR, "搜索词不能为空");
            Integer count = request.getCount();
            ThrowUtils.throwIf(count == null || count <= 0 || count > MAX_IMPORT_COUNT,
                    ErrorCode.PARAMS_ERROR, "抓取数量必须在 1 ~ " + MAX_IMPORT_COUNT + " 之间");
            executeRequest.setSearchText(searchText);
            executeRequest.setCount(count);
            executeRequest.setNamePrefix(StrUtil.blankToDefault(request.getNamePrefix(), searchText));
            totalCount = count;
        }

        // 先落库任务，再异步执行，保证提交接口可以立即返回 taskId
        ImportTask task = new ImportTask();
        task.setUserId(loginUser.getId());
        task.setTaskType(executeRequest.getTaskType());
        task.setSource(JSONUtil.toJsonStr(executeRequest));
        task.setStatus(ImportTaskStatusEnum.PENDING.getValue());
        task.setTotalCount(totalCount);
        task.setSuccessCount(0);
        task.setFailCount(0);
        task.setCreateTime(new Date());
        task.setUpdateTime(new Date());
        boolean saved = this.save(task);
        ThrowUtils.throwIf(!saved, ErrorCode.OPERATION_ERROR, "任务创建失败");

        Long taskId = task.getId();
        try {
            importTaskExecutor.execute(() -> executeTask(taskId, executeRequest, loginUser));
        } catch (RejectedExecutionException e) {
            log.error("导入任务提交被拒绝，线程池已满，taskId = {}", taskId, e);
            finishTask(taskId, ImportTaskStatusEnum.FAILED, "任务队列繁忙，请稍后重试");
            throw new BusinessException(ErrorCode.OPERATION_ERROR, "任务队列繁忙，请稍后重试");
        }
        log.info("导入任务已提交，taskId = {}, taskType = {}", taskId, executeRequest.getTaskType());
        return taskId;
    }

    @Override
    public ImportTask getTaskForUser(Long taskId, User loginUser) {
        ThrowUtils.throwIf(taskId == null || taskId <= 0, ErrorCode.PARAMS_ERROR);
        ThrowUtils.throwIf(loginUser == null, ErrorCode.NO_AUTH_ERROR);
        ImportTask task = this.getById(taskId);
        ThrowUtils.throwIf(task == null, ErrorCode.NOT_FOUND_ERROR, "任务不存在");
        if (!ObjUtil.equal(task.getUserId(), loginUser.getId()) && !userService.isAdmin(loginUser)) {
            throw new BusinessException(ErrorCode.NO_AUTH_ERROR, "无权查看该任务");
        }
        return task;
    }

    /**
     * 启动兜底：服务重启后内存中的执行现场已丢失，把遗留的 RUNNING 任务统一置为 FAILED，
     * 避免任务永久卡在执行中
     */
    @PostConstruct
    public void recoverInterruptedTasks() {
        try {
            List<ImportTask> runningTasks = baseMapper.selectRunningTasks();
            if (CollUtil.isEmpty(runningTasks)) {
                return;
            }
            for (ImportTask task : runningTasks) {
                finishTask(task.getId(), ImportTaskStatusEnum.FAILED, STARTUP_INTERRUPT_MESSAGE);
            }
            log.warn("启动兜底完成，{} 个中断的导入任务已置为失败", runningTasks.size());
        } catch (Exception e) {
            // 兜底失败不能阻断服务启动，交由超时回收继续处理
            log.error("启动兜底处理中断任务失败", e);
        }
    }

    /**
     * 超时回收：每分钟扫描一次，把 RUNNING 超过 30 分钟未更新的任务置为 FAILED
     */
    @Scheduled(fixedDelay = 60_000)
    public void recycleTimeoutTasks() {
        LocalDateTime threshold = LocalDateTime.now().minusMinutes(RUNNING_TIMEOUT_MINUTES);
        try {
            int count = baseMapper.timeoutRunningTasks(threshold);
            if (count > 0) {
                log.warn("超时回收完成，{} 个 RUNNING 任务已置为失败", count);
            }
        } catch (Exception e) {
            log.error("超时回收 RUNNING 任务失败", e);
        }
    }

    /**
     * 异步执行任务：解析图片地址 -> 逐张上传 -> 更新进度
     */
    private void executeTask(Long taskId, ImportTaskSubmitRequest request, User loginUser) {
        // 状态机：只有 PENDING 的任务才会被置为 RUNNING，避免重复执行
        boolean started = this.lambdaUpdate()
                .eq(ImportTask::getId, taskId)
                .eq(ImportTask::getStatus, ImportTaskStatusEnum.PENDING.getValue())
                .set(ImportTask::getStatus, ImportTaskStatusEnum.RUNNING.getValue())
                .set(ImportTask::getUpdateTime, new Date())
                .update();
        if (!started) {
            log.warn("导入任务状态不是待执行，跳过，taskId = {}", taskId);
            return;
        }
        ImportTaskStatusEnum status = ImportTaskStatusEnum.FAILED;
        String errorMessage = null;
        int successCount = 0;
        int failCount = 0;
        try {
            List<String> fileUrls = resolveFileUrls(request);
            if (fileUrls.isEmpty()) {
                errorMessage = "未解析到可导入的图片链接";
                return;
            }
            // 以实际解析到的数量为准，方便前端计算进度百分比
            updateTotalCount(taskId, fileUrls.size());
            String lastError = null;
            String namePrefix = request.getNamePrefix();
            for (int i = 0; i < fileUrls.size(); i++) {
                String fileUrl = fileUrls.get(i);
                PictureUploadRequest uploadRequest = new PictureUploadRequest();
                uploadRequest.setFileUrl(fileUrl);
                uploadRequest.setPicName(namePrefix + (i + 1));
                try {
                    pictureService.uploadPicture(fileUrl, uploadRequest, loginUser);
                    successCount++;
                } catch (Exception e) {
                    failCount++;
                    lastError = e.getMessage();
                    log.warn("导入图片失败，taskId = {}, url = {}", taskId, fileUrl, e);
                }
                updateProgress(taskId, successCount, failCount);
            }
            if (successCount == 0) {
                status = ImportTaskStatusEnum.FAILED;
            } else if (failCount > 0) {
                status = ImportTaskStatusEnum.PARTIAL_SUCCESS;
            } else {
                status = ImportTaskStatusEnum.SUCCESS;
            }
            if (failCount > 0) {
                errorMessage = failCount + " 张图片导入失败";
                if (StrUtil.isNotBlank(lastError)) {
                    errorMessage += "：" + lastError;
                }
            }
        } catch (Exception e) {
            log.error("导入任务执行失败，taskId = {}", taskId, e);
            status = ImportTaskStatusEnum.FAILED;
            errorMessage = "任务执行失败：" + e.getMessage();
        } finally {
            // 无论成功还是异常都必须写入终态，保证任务不会永久停留在 RUNNING
            try {
                finishTask(taskId, status, errorMessage);
                log.info("导入任务执行结束，taskId = {}, status = {}, success = {}, fail = {}",
                        taskId, status.getValue(), successCount, failCount);
            } catch (Exception e) {
                log.error("导入任务终态更新失败，taskId = {}", taskId, e);
            }
        }
    }

    /**
     * 解析待导入的图片地址：URL 列表直接使用，关键词抓取则解析搜索结果页
     */
    private List<String> resolveFileUrls(ImportTaskSubmitRequest request) {
        if (ImportTaskTypeEnum.URL_LIST.getValue().equals(request.getTaskType())) {
            return request.getUrls();
        }
        return scrapeImageUrls(request.getSearchText(), request.getCount());
    }

    /**
     * 抓取 Bing 图片搜索结果，返回去重后的图片地址
     */
    private List<String> scrapeImageUrls(String searchText, int count) {
        String fetchUrl = String.format("https://cn.bing.com/images/async?q=%s&mmasync=1",
                URLUtil.encode(searchText));
        Document document;
        try {
            document = Jsoup.connect(fetchUrl)
                    .userAgent(SCRAPE_USER_AGENT)
                    .timeout(SCRAPE_TIMEOUT_MS)
                    .get();
        } catch (Exception e) {
            log.error("获取页面失败，url = {}", fetchUrl, e);
            throw new BusinessException(ErrorCode.OPERATION_ERROR, "获取页面失败：" + e.getMessage());
        }
        Element div = document.getElementsByClass("dgControl").first();
        if (ObjUtil.isEmpty(div)) {
            throw new BusinessException(ErrorCode.OPERATION_ERROR, "获取元素失败");
        }
        Elements imgElementList = div.select("img.mimg");
        Set<String> fileUrls = new LinkedHashSet<>();
        for (Element imgElement : imgElementList) {
            String fileUrl = imgElement.attr("src");
            if (StrUtil.isBlank(fileUrl)) {
                continue;
            }
            // 处理图片地址的转义与对象存储冲突问题：只保留 ? 之前的部分
            int questionMarkIndex = fileUrl.indexOf("?");
            if (questionMarkIndex > -1) {
                fileUrl = fileUrl.substring(0, questionMarkIndex);
            }
            fileUrls.add(fileUrl.trim());
            if (fileUrls.size() >= count) {
                break;
            }
        }
        return new ArrayList<>(fileUrls);
    }

    /**
     * 清洗用户提交的 URL 列表：去空、去重
     */
    private List<String> normalizeUrls(List<String> urls) {
        if (CollUtil.isEmpty(urls)) {
            return new ArrayList<>();
        }
        Set<String> normalized = new LinkedHashSet<>();
        for (String url : urls) {
            String trimmed = StrUtil.trim(url);
            if (StrUtil.isNotBlank(trimmed)) {
                normalized.add(trimmed);
            }
        }
        return new ArrayList<>(normalized);
    }

    private void updateTotalCount(Long taskId, int totalCount) {
        this.lambdaUpdate()
                .eq(ImportTask::getId, taskId)
                .set(ImportTask::getTotalCount, totalCount)
                .set(ImportTask::getUpdateTime, new Date())
                .update();
    }

    private void updateProgress(Long taskId, int successCount, int failCount) {
        this.lambdaUpdate()
                .eq(ImportTask::getId, taskId)
                .set(ImportTask::getSuccessCount, successCount)
                .set(ImportTask::getFailCount, failCount)
                .set(ImportTask::getUpdateTime, new Date())
                .update();
    }

    private void finishTask(Long taskId, ImportTaskStatusEnum status, String errorMessage) {
        String message = errorMessage;
        if (message != null && message.length() > MAX_ERROR_MESSAGE_LENGTH) {
            message = message.substring(0, MAX_ERROR_MESSAGE_LENGTH);
        }
        this.lambdaUpdate()
                .eq(ImportTask::getId, taskId)
                .set(ImportTask::getStatus, status.getValue())
                .set(ImportTask::getErrorMessage, message)
                .set(ImportTask::getFinishTime, new Date())
                .set(ImportTask::getUpdateTime, new Date())
                .update();
    }
}
