package com.tianji.promotion.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

import java.util.concurrent.Executor;
import java.util.concurrent.ThreadPoolExecutor;

/**
 * @author caohuisheng
 * @version 1.0.0
 * @since 2026/7/22
 */
@Configuration
public class PromotionConfig {

    @Bean
    public Executor generateExchangeCodeExecutor(){
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(2); //核心线程数
        executor.setMaxPoolSize(5); //最大线程数
        executor.setQueueCapacity(200); //队列大小
        executor.setThreadNamePrefix("exchange-code-handler-"); //线程名称前缀
        executor.setRejectedExecutionHandler(new ThreadPoolExecutor.CallerRunsPolicy()); //拒绝策略
        executor.initialize();
        return executor;
    }

    @Bean
    public Executor discountSolutionExecutor(){
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(16); //核心线程数
        executor.setMaxPoolSize(16); //最大线程数
        executor.setQueueCapacity(1000); //队列大小
        executor.setThreadNamePrefix("discount-solution-calculator-"); //线程名称前缀
        executor.setRejectedExecutionHandler(new ThreadPoolExecutor.AbortPolicy()); //拒绝策略
        executor.initialize();
        return executor;
    }

}
