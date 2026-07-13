package com.tianji.learning.task;

import com.tianji.common.utils.CollUtils;
import com.tianji.learning.domain.po.LearningLesson;
import com.tianji.learning.enums.LessonStatus;
import com.tianji.learning.service.ILearningLessonService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.Collectors;

/**
 * @author caohuisheng
 * @version 1.0.0
 * @since 2026/7/10
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class LearningLessonTask {

    private final ILearningLessonService lessonService;

    @Scheduled(cron = "0/30 * * * * ?")
    public void updateLearningLessonStatus(){
        List<LearningLesson> list = lessonService.lambdaQuery()
                .ne(LearningLesson::getStatus, LessonStatus.EXPIRED)
                .le(LearningLesson::getExpireTime, LocalDateTime.now())
                .list();
        if(CollUtils.isNotEmpty(list)){
            lessonService.lambdaUpdate()
                    .set(LearningLesson::getStatus, LessonStatus.EXPIRED)
                    .in(LearningLesson::getId, list.stream().map(LearningLesson::getId).collect(Collectors.toList()))
                    .update();
        }
        log.info("更新过期的课表状态，size:{}", list.size());
    }

}
