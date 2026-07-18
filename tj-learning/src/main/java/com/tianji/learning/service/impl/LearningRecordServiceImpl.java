package com.tianji.learning.service.impl;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.tianji.api.client.course.CourseClient;
import com.tianji.api.dto.course.CourseFullInfoDTO;
import com.tianji.api.dto.leanring.LearningLessonDTO;
import com.tianji.api.dto.leanring.LearningRecordDTO;
import com.tianji.common.autoconfigure.mq.RabbitMqHelper;
import com.tianji.common.constants.MqConstants;
import com.tianji.common.exceptions.BizIllegalException;
import com.tianji.common.utils.BeanUtils;
import com.tianji.common.utils.UserContext;
import com.tianji.learning.domain.dto.LearningRecordFormDTO;
import com.tianji.learning.domain.po.LearningLesson;
import com.tianji.learning.domain.po.LearningRecord;
import com.tianji.learning.enums.LessonStatus;
import com.tianji.learning.enums.SectionType;
import com.tianji.learning.mapper.LearningRecordMapper;
import com.tianji.learning.service.ILearningLessonService;
import com.tianji.learning.service.ILearningRecordService;
import com.tianji.learning.utils.LearningRecordDelayTaskHandler;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * <p>
 * 学习记录表 服务实现类
 * </p>
 *
 * @author caohuisheng
 * @since 2026-07-05
 */
@Service
@RequiredArgsConstructor
public class LearningRecordServiceImpl extends ServiceImpl<LearningRecordMapper, LearningRecord> implements ILearningRecordService {

    private final ILearningLessonService lessonService;
    private final CourseClient courseClient;
    private final LearningRecordDelayTaskHandler taskHandler;
    private final RabbitMqHelper mqHelper;

    @Override
    public LearningLessonDTO queryLearningRecordByCourse(Long courseId) {
        // 1.查询对应的课表
        Long userId = UserContext.getUser();
        LearningLesson lesson = lessonService.queryByUserAndCourseId(userId, courseId);
        LearningLessonDTO res = new LearningLessonDTO();
        res.setId(lesson.getId());
        res.setLatestSectionId(lesson.getLatestSectionId());
        // 2.查询对应的学习记录
        List<LearningRecord> recordList = lambdaQuery().eq(LearningRecord::getUserId, userId)
                .eq(LearningRecord::getLessonId, lesson.getId()).list();
        List<LearningRecordDTO> records = BeanUtils.copyList(recordList, LearningRecordDTO.class);
        res.setRecords(records);
        return res;
    }

    @Override
    @Transactional
    public void addLearningRecord(LearningRecordFormDTO recordDTO) {
        // 1.获取当前用户
        Long userId = UserContext.getUser();
        // 2.判断是否是考试
        if(recordDTO.getSectionType() == SectionType.EXAM){
            handleExamRecord(userId, recordDTO);
        }else{
            handleVideoRecord2(userId, recordDTO);
        }
    }

    private void handleExamRecord(Long userId, LearningRecordFormDTO recordDTO) {
        // 1.新增学习记录
        LearningRecord record = new LearningRecord();
        record.setLessonId(recordDTO.getLessonId());
        record.setSectionId(recordDTO.getSectionId());
        record.setMoment(recordDTO.getMoment());
        record.setUserId(userId);
        record.setFinished(true);
        record.setFinishTime(recordDTO.getCommitTime());
        this.save(record);
        // 2.更新课表已学习小节数
        updateLessonLearnedSections(recordDTO);
    }

    private void handleVideoRecord(Long userId, LearningRecordFormDTO recordDTO) {
        // 1.判断学习记录是否存在
        LearningRecord oldRecord = lambdaQuery().eq(LearningRecord::getLessonId, recordDTO.getLessonId())
                .eq(LearningRecord::getSectionId, recordDTO.getSectionId())
                .one();
        if(oldRecord != null){
            // 2.存在，更新学习记录
            boolean finished = recordDTO.getMoment() * 2 >= recordDTO.getDuration() && !oldRecord.getFinished();
            lambdaUpdate().set(LearningRecord::getMoment, recordDTO.getMoment())
                    .set(finished, LearningRecord::getFinished, finished)
                    .set(finished, LearningRecord::getFinishTime, recordDTO.getCommitTime())
                    .eq(LearningRecord::getId, oldRecord.getId())
                    .update();
            if(finished){
                updateLessonLearnedSections(recordDTO);
            }else{
                updateLessonLatest(recordDTO);
            }
        }else{
            // 3.不存在
            // 3.1.新增学习记录
            LearningRecord record = BeanUtils.copyBean(recordDTO, LearningRecord.class);
            record.setUserId(userId);
            this.save(record);
            // 3.2.更新课表最近学习小节、最近学习时间
            updateLessonLatest(recordDTO);
        }
    }

    // 更新课表已学习小节数
    private void updateLessonLearnedSections(LearningRecordFormDTO recordDTO) {
        // 1.查询课表
        LearningLesson lesson = lessonService.getById(recordDTO.getLessonId());
        if(lesson == null){
            throw new BizIllegalException("课表不存在");
        }
        // 2.判断是否学完全部小节
        CourseFullInfoDTO cInfo = courseClient.getCourseInfoById(lesson.getCourseId(), false, false);
        boolean allLearned = lesson.getLearnedSections() + 1 >= cInfo.getSectionNum();
        // 3.更新课表
        lessonService.lambdaUpdate().setSql("learned_sections = learned_sections+1")
                .set(allLearned, LearningLesson::getStatus, LessonStatus.FINISHED.getValue())
                .eq(LearningLesson::getId, recordDTO.getLessonId())
                .update();
    }

    // 更新课表最近学习小节、最近学习时间
    private void updateLessonLatest(LearningRecordFormDTO recordDTO) {
        // 1.查询课表
        LearningLesson lesson = lessonService.getById(recordDTO.getLessonId());
        if(lesson == null){
            throw new BizIllegalException("课表不存在");
        }
        lessonService.lambdaUpdate()
                .set(LearningLesson::getLatestSectionId, recordDTO.getSectionId())
                .set(LearningLesson::getLatestLearnTime, recordDTO.getCommitTime())
                .set(lesson.getLearnedSections() == 0, LearningLesson::getStatus, LessonStatus.LEARNING)
                .eq(LearningLesson::getId, lesson.getId())
                .update();
    }

    private void handleVideoRecord2(Long userId, LearningRecordFormDTO recordDTO) {
        // 1.判断学习记录是否存在
        LearningRecord oldRecord = queryOldRecord(recordDTO.getLessonId(), recordDTO.getSectionId());
        if(oldRecord != null){
            // 2.存在
            // 判断是否是第一次学完
            boolean fistFinished = recordDTO.getMoment() * 2 >= recordDTO.getDuration() && !oldRecord.getFinished();
            if(fistFinished){
                // 更新学习记录
                lambdaUpdate().set(LearningRecord::getMoment, recordDTO.getMoment())
                        .set(LearningRecord::getFinished, fistFinished)
                        .set(LearningRecord::getFinishTime, recordDTO.getCommitTime())
                        .eq(LearningRecord::getId, oldRecord.getId())
                        .update();
                // 删除redis缓存
                taskHandler.cleanRecordCache(recordDTO.getLessonId(), recordDTO.getSectionId());
                // 更新课表已学习小节数
                updateLessonLearnedSections(recordDTO);
                // 发送添加积分记录消息
                mqHelper.send(MqConstants.Exchange.LEARNING_EXCHANGE, MqConstants.Key.LEARN_SECTION, userId);
            }else{
                // 添加延迟任务
                LearningRecord record = new LearningRecord();
                record.setLessonId(recordDTO.getLessonId());
                record.setSectionId(recordDTO.getSectionId());
                record.setMoment(recordDTO.getMoment());
                record.setFinished(oldRecord.getFinished());
                record.setId(oldRecord.getId());
                taskHandler.addLearningRecordTask(record);
            }
        }else{
            // 3.不存在
            // 3.1.新增学习记录
            LearningRecord record = BeanUtils.copyBean(recordDTO, LearningRecord.class);
            record.setUserId(userId);
            this.save(record);
            // 3.2.更新课表最近学习小节、最近学习时间
            updateLessonLatest(recordDTO);
        }
    }

    private LearningRecord queryOldRecord(Long lessonId, Long sectionId){
        // 1.查询缓存
        LearningRecord record = taskHandler.readRecordCache(lessonId, sectionId);
        // 2.命中，直接返回
        if (record != null) {
            return record;
        }
        // 3.未命中，查询数据库
        record = lambdaQuery().eq(LearningRecord::getLessonId, lessonId)
                .eq(LearningRecord::getSectionId, sectionId)
                .one();
        if(record == null){
            return null;
        }
        // 4.写入缓存
        taskHandler.writeLearningRecordCache(record);
        return record;
    }

}
