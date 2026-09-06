package com.tianji.learning.mq;

import com.tianji.api.dto.leanring.LearningRecordUpdateDTO;
import com.tianji.common.constants.MqConstants;
import com.tianji.common.utils.UserContext;
import com.tianji.learning.domain.dto.LearningRecordFormDTO;
import com.tianji.learning.domain.vo.LearningLessonVO;
import com.tianji.learning.enums.SectionType;
import com.tianji.learning.service.ILearningLessonService;
import com.tianji.learning.service.ILearningRecordService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.core.ExchangeTypes;
import org.springframework.amqp.rabbit.annotation.Exchange;
import org.springframework.amqp.rabbit.annotation.Queue;
import org.springframework.amqp.rabbit.annotation.QueueBinding;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;

/**
 * @author caohuisheng
 * @version 1.0.0
 * @since 2026/7/16
 */
@Component
@Slf4j
@RequiredArgsConstructor
public class CommitLearningRecordListener {

    private final ILearningRecordService learningRecordService;
    private final ILearningLessonService learningLessonService;

    @RabbitListener(bindings = @QueueBinding(
            value = @Queue(value = "learning.record.queue", durable = "true"),
            exchange = @Exchange(name = MqConstants.Exchange.LEARNING_EXCHANGE, type = ExchangeTypes.TOPIC),
            key = MqConstants.Key.LEARNING_RECORD_UPDATE_KEY
    ))
    public void listenLearningRecordUpdate(LearningRecordUpdateDTO learningRecordUpdateDTO){
        log.debug("监听到更新学习记录消息, {}", learningRecordUpdateDTO);
        Long courseId = learningRecordUpdateDTO.getCourseId();
        Long sectionId = learningRecordUpdateDTO.getSectionId();
        Long userId = learningRecordUpdateDTO.getUserId();
        UserContext.setUser(userId);
        // 查询课表
        LearningLessonVO lesson = learningLessonService.queryLessonByCourseId(courseId);
        if (lesson == null) {
            log.error("课表不存在, courseId:{}", courseId);
            return;
        }
        // 新增学习记录
        LearningRecordFormDTO dto = new LearningRecordFormDTO();
        dto.setSectionType(SectionType.EXAM);
        dto.setLessonId(lesson.getId());
        dto.setSectionId(sectionId);
        dto.setDuration(0);
        dto.setMoment(0);
        dto.setCommitTime(LocalDateTime.now());
        learningRecordService.addLearningRecord(dto);
    }

}
