package com.tianji.exam.service.impl;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.tianji.api.client.course.CatalogueClient;
import com.tianji.api.client.course.CourseClient;
import com.tianji.api.client.learning.LearningClient;
import com.tianji.api.dto.course.CataSimpleInfoDTO;
import com.tianji.api.dto.course.CourseSimpleInfoDTO;
import com.tianji.api.dto.exam.QuestionDTO;
import com.tianji.api.dto.leanring.LearningRecordUpdateDTO;
import com.tianji.common.autoconfigure.mq.RabbitMqHelper;
import com.tianji.common.constants.MqConstants;
import com.tianji.common.domain.dto.PageDTO;
import com.tianji.common.domain.query.PageQuery;
import com.tianji.common.exceptions.BizIllegalException;
import com.tianji.common.utils.BeanUtils;
import com.tianji.common.utils.CollUtils;
import com.tianji.common.utils.DateUtils;
import com.tianji.common.utils.UserContext;
import com.tianji.exam.constants.ExamType;
import com.tianji.exam.domain.dto.AddExamDTO;
import com.tianji.exam.domain.dto.CommitExamDTO;
import com.tianji.exam.domain.po.ExamQuestion;
import com.tianji.exam.domain.po.ExamRecord;
import com.tianji.exam.domain.vo.AddExamVO;
import com.tianji.exam.domain.vo.ExamPageVO;
import com.tianji.exam.mapper.ExamRecordMapper;
import com.tianji.exam.service.IExamQuestionService;
import com.tianji.exam.service.IExamRecordService;
import com.tianji.exam.service.IQuestionService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * <p>
 * 考试记录 服务实现类
 * </p>
 *
 * @author caohuisheng
 * @since 2026-09-02
 */
@Service
@RequiredArgsConstructor
public class ExamRecordServiceImpl extends ServiceImpl<ExamRecordMapper, ExamRecord> implements IExamRecordService {

    private final LearningClient learningClient;
    private final IQuestionService questionService;
    private final IExamQuestionService examQuestionService;
    private final RabbitMqHelper mqHelper;
    private final CourseClient courseClient;
    private final CatalogueClient catalogueClient;


    @Override
    public AddExamVO addExamRecord(AddExamDTO addExamDTO) {
        // 1.判断是否购买课程
        Long lessonId = learningClient.isLessonValid(addExamDTO.getCourseId());
        if (lessonId == null) {
            throw new BizIllegalException("您尚未购买当前课程！");
        }
        // 2.如果是考试，判断是否已经考过了
        if (addExamDTO.getType() == ExamType.EXAM.getValue()){
            Long userId = UserContext.getUser();
            Integer count = lambdaQuery()
                    .eq(ExamRecord::getUserId, userId)
                    .eq(ExamRecord::getCourseId, addExamDTO.getCourseId())
                    .eq(ExamRecord::getSectionId, addExamDTO.getSectionId())
                    .count();
            if (count > 0) {
                throw new BizIllegalException("您已经参加过该考试了！");
            }
        }
        // 3.新增考试记录
        ExamRecord examRecord = BeanUtils.copyBean(addExamDTO, ExamRecord.class);
        examRecord.setUserId(UserContext.getUser());
        save(examRecord);
        // 4.查询考试题目信息
        List<QuestionDTO> questionDTOs = questionService.queryQuestionByBizId(addExamDTO.getSectionId());
        List<AddExamVO.QuestionDetail> questionDetails = BeanUtils.copyList(questionDTOs, AddExamVO.QuestionDetail.class);
        return new AddExamVO().setId(examRecord.getId()).setQuestions(questionDetails);
    }

    @Override
    @Transactional
    public void commitExam(CommitExamDTO commitExamDTO) {
        // 1.查询考试记录
        Long examId = commitExamDTO.getId();
        Long userId = UserContext.getUser();
        ExamRecord examRecord = getById(examId);
        // 判断考试记录是否存在
        if (examRecord == null) {
            throw new BizIllegalException("考试记录不存在！");
        }
        // 判断是否属于当前用户
        if (!examRecord.getUserId().equals(UserContext.getUser())) {
            throw new BizIllegalException("该考试记录不是当前用户的！");
        }
        // 判断是否重复提交
        if (examRecord.getCommitTime() != null) {
            throw new BizIllegalException("不能重复提交考试记录！");
        }
        // 2.自动批阅
        List<QuestionDTO> questions = questionService.queryQuestionByBizId(examRecord.getSectionId());
        Map<Long, QuestionDTO> questionMap = questions.stream().collect(Collectors.toMap(QuestionDTO::getId, Function.identity()));
        int totalScore = 0;
        List<CommitExamDTO.QuestionAnswer> questionAnswers = commitExamDTO.getExamDetails();
        List<ExamQuestion> examQuestions = new ArrayList<>(questionAnswers.size());
        for (CommitExamDTO.QuestionAnswer questionAnswer : questionAnswers) {
            QuestionDTO question = questionMap.get(questionAnswer.getQuestionId());
            if (question == null) {
                throw new BizIllegalException("问题不存在！");
            }
            int score = 0;
            boolean correct = false;
            if(question.getAnswer().equals(questionAnswer.getAnswer())){
                score = question.getScore();
                correct = true;
            }
            totalScore += score;
            ExamQuestion examQuestion = new ExamQuestion();
            examQuestion.setExamId(examRecord.getId());
            examQuestion.setQuestionId(question.getId());
            examQuestion.setAnswer(questionAnswer.getAnswer());
            examQuestion.setScore(score);
            examQuestion.setCorrect(correct);
            examQuestions.add(examQuestion);
        }
        // 3.更新考试记录
        ExamRecord examRecordUpdate = new ExamRecord().setId(examId).setScore(totalScore).setCommitTime(LocalDateTime.now());
        updateById(examRecordUpdate);
        // 4.保存提交的考试问题的回答
        examQuestionService.saveBatch(examQuestions);
        // 5.通知学习中心提交学习记录
        if(examRecord.getType() == ExamType.EXAM.getValue()){
            mqHelper.send(MqConstants.Exchange.LEARNING_EXCHANGE, MqConstants.Key.LEARNING_RECORD_UPDATE_KEY,
                    LearningRecordUpdateDTO.of(examRecord.getCourseId(), examRecord.getSectionId(), userId));
        }
    }

    @Override
    public PageDTO<ExamPageVO> queryExamRecordByPage(PageQuery query) {
        // 1.分页查询考试记录
        Long userId = UserContext.getUser();
        Page<ExamRecord> page = lambdaQuery()
                .eq(ExamRecord::getUserId, userId)
                .isNotNull(ExamRecord::getCommitTime)
                .page(query.toMpPageDefaultSortByCreateTimeDesc());
        List<ExamRecord> records = page.getRecords();
        if (CollUtils.isEmpty(records)) {
            return PageDTO.empty(page);
        }
        // 2.查询课程信息
        Set<Long> courseIds = records.stream().map(ExamRecord::getCourseId).collect(Collectors.toSet());
        List<CourseSimpleInfoDTO> courses = courseClient.getSimpleInfoList(courseIds);
        Map<Long, CourseSimpleInfoDTO> courseMap = new HashMap<>();
        if (CollUtils.isNotEmpty(courses)) {
            courseMap = courses.stream().collect(Collectors.toMap(CourseSimpleInfoDTO::getId, Function.identity()));
        }
        // 3.查询小节信息
        Set<Long> sectionIds = records.stream().map(ExamRecord::getSectionId).collect(Collectors.toSet());
        List<CataSimpleInfoDTO> catas = catalogueClient.batchQueryCatalogue(sectionIds);
        Map<Long, CataSimpleInfoDTO> cataMap = new HashMap<>();
        if (CollUtils.isNotEmpty(catas)) {
            cataMap = catas.stream().collect(Collectors.toMap(CataSimpleInfoDTO::getId, Function.identity()));
        }
        // 4.封装数据返回
        List<ExamPageVO> vos = new ArrayList<>(records.size());
        for (ExamRecord record : records) {
            ExamPageVO vo = BeanUtils.copyBean(record, ExamPageVO.class);
            long duration = DateUtils.between(record.getCreateTime(), record.getCommitTime()).toSeconds();
            vo.setDuration((int)duration);
            CourseSimpleInfoDTO course = courseMap.get(record.getCourseId());
            if (course != null) {
                vo.setCourseName(course.getName());
            }
            CataSimpleInfoDTO cata = cataMap.get(record.getSectionId());
            if (cata != null) {
                vo.setSectionName(cata.getName());
            }
            vos.add(vo);
        }
        return PageDTO.of(page, vos);
    }
}
