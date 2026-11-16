package com.leisure.gallery.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

import java.util.concurrent.ThreadPoolExecutor;

/**
 * 批量导入任务线程池
 * <p>
 * 独立线程池，避免占用默认 @Async 线程池影响其他异步任务。
 */
@Configuration
public class ImportTaskExecutorConfig {

    public static final String IMPORT_TASK_EXECUTOR = "importTaskExecutor";

    @Bean(name = IMPORT_TASK_EXECUTOR)
    public ThreadPoolTaskExecutor importTaskExecutor() {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(2);
        executor.setMaxPoolSize(4);
        executor.setQueueCapacity(100);
        executor.setThreadNamePrefix("import-task-");
        // 队列满时直接拒绝，由提交方兜底提示，避免任务堆积拖垮服务
        executor.setRejectedExecutionHandler(new ThreadPoolExecutor.AbortPolicy());
        executor.setWaitForTasksToCompleteOnShutdown(true);
        executor.setAwaitTerminationSeconds(60);
        executor.initialize();
        return executor;
    }
}
