package com.tianji.remark.task;

import com.tianji.remark.service.ILikedRecordRedisService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * @author caohuisheng
 * @version 1.0.0
 * @since 2026/7/17
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class LikedTimesCheckTask {

    private static final List<String> BIZ_TYPES = List.of("QA", "NOTE");
    private static final Integer BIZ_BATCH_SIZE = 30;

    private final ILikedRecordRedisService likedRecordService;

    @Scheduled(fixedDelay = 20000)
    public void checkLikedTimes(){
        log.debug("同步点赞数定时任务开始执行");
        for (String bizType : BIZ_TYPES) {
            likedRecordService.checkLikedTimes(bizType, BIZ_BATCH_SIZE);
        }
    }

}
