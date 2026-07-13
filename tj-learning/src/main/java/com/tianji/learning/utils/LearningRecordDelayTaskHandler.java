package com.tianji.learning.utils;

import com.tianji.common.utils.JsonUtils;
import com.tianji.common.utils.StringUtils;
import com.tianji.learning.domain.po.LearningLesson;
import com.tianji.learning.domain.po.LearningRecord;
import com.tianji.learning.mapper.LearningRecordMapper;
import com.tianji.learning.service.ILearningLessonService;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import javax.annotation.PostConstruct;
import javax.annotation.PreDestroy;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Objects;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.DelayQueue;

/**
 * @author caohuisheng
 * @version 1.0.0
 * @since 2026/7/10
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class LearningRecordDelayTaskHandler {

    private DelayQueue<DelayTask<RecordTaskData>> delayQueue = new DelayQueue<>();
    private final static String LEARNING_RECORD_KEY = "learning:record:{}";
    private static volatile boolean begin = true;

    private final StringRedisTemplate redisTemplate;
    private final ILearningLessonService lessonService;
    private final LearningRecordMapper recordMapper;

    @PostConstruct
    public void init(){
        CompletableFuture.runAsync(this::handleDelayTask);
        log.debug("初始化延迟任务");
    }

    @PreDestroy
    public void destroy(){
        begin = false;
        log.debug("延迟任务停止执行");
    }

    public void handleDelayTask(){
        while(begin){
            try {
                // 1.获取延迟任务
                DelayTask<RecordTaskData> task = delayQueue.take();
                RecordTaskData data = task.getData();
                log.debug("执行异步延迟任务，lessonId:{}, sectionId:{}", data.getLessonId(), data.getSectionId());
                // 2.查询缓存
                LearningRecord record = readRecordCache(data.getLessonId(), data.getSectionId());
                // 3.判断数据是否一致
                if(!Objects.equals(data.getMoment(), record.getMoment())){
                    // 不一致，不需要更新数据库
                    continue;
                }
                // 4.一致，更新数据库
                // 4.1.更新学习记录
                record.setFinished(null);
                recordMapper.updateById(record);
                // 4.2.更新课表最近学习小节、时间
                LearningLesson lesson = new LearningLesson();
                lesson.setId(data.getLessonId());
                lesson.setLatestSectionId(data.getSectionId());
                lesson.setLatestLearnTime(LocalDateTime.now());
                lessonService.updateById(lesson);
            } catch (InterruptedException e) {
                log.error("处理延迟任务异常", e);
            }
        }
    }

    public void addLearningRecordTask(LearningRecord record){
        // 1.缓存到redis
        writeLearningRecordCache(record);
        // 2.提交任务到延迟队列
        delayQueue.add(new DelayTask<>(new RecordTaskData(record), Duration.ofSeconds(20)));
    }

    public void writeLearningRecordCache(LearningRecord record){
        log.debug("更新学习记录的缓存数据");
        try {
            String key = StringUtils.format(LEARNING_RECORD_KEY, record.getLessonId());
            String json = JsonUtils.toJsonStr(new RecordCacheData(record));
            redisTemplate.opsForHash().put(key, record.getSectionId().toString(), json);
            redisTemplate.expire(key, Duration.ofMinutes(1));
        } catch (Exception e) {
            log.error("更新学习记录的缓存数据异常", e);
        }
    }

    public LearningRecord readRecordCache(Long lessonId, Long sectionId){
        try {
            String key = StringUtils.format(LEARNING_RECORD_KEY, lessonId);
            Object cacheData = redisTemplate.opsForHash().get(key, sectionId.toString());
            if (cacheData == null) {
                return null;
            }
            return JsonUtils.toBean(cacheData.toString(), LearningRecord.class);
        } catch (Exception e) {
            log.error("读取缓存数据异常", e);
            return null;
        }
    }

    public void cleanRecordCache(Long lessonId, Long sectionId){
        String key = StringUtils.format(LEARNING_RECORD_KEY, lessonId);
        redisTemplate.opsForHash().delete(key, sectionId.toString());
    }

    @Data
    @NoArgsConstructor
    private static class RecordCacheData{
        private Long id;
        private Integer moment;
        private Boolean finished;

        public RecordCacheData(LearningRecord record) {
            this.id = record.getId();
            this.moment = record.getMoment();
            this.finished = record.getFinished();
        }
    }

    @Data
    @NoArgsConstructor
    private static class RecordTaskData{
        private Long lessonId;
        private Long sectionId;
        private Integer moment;

        public RecordTaskData(LearningRecord record) {
            this.lessonId = record.getLessonId();
            this.sectionId = record.getSectionId();
            this.moment = record.getMoment();
        }
    }

}
