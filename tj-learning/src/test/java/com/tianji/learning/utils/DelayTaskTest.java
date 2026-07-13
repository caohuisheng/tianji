package com.tianji.learning.utils;

import lombok.extern.slf4j.Slf4j;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.concurrent.DelayQueue;

/**
 * @author caohuisheng
 * @version 1.0.0
 * @since 2026/7/10
 */
@Slf4j
public class DelayTaskTest {

    @Test
    void testDelayQueue() throws InterruptedException {
        DelayQueue<DelayTask<String>> queue = new DelayQueue<>();
        queue.add(new DelayTask<>("延迟任务3", Duration.ofSeconds(7)));
        queue.add(new DelayTask<>("延迟任务2", Duration.ofSeconds(6)));
        queue.add(new DelayTask<>("延迟任务1", Duration.ofSeconds(5)));
        while (!queue.isEmpty()){
            DelayTask<String> task = queue.take();
            log.info("开始执行延迟任务：{}", task.getData());
        }
    }

}
