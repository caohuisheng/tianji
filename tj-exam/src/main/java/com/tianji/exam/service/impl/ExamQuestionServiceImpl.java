package com.tianji.exam.service.impl;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.tianji.api.dto.exam.QuestionDTO;
import com.tianji.common.utils.BeanUtils;
import com.tianji.common.utils.CollUtils;
import com.tianji.exam.domain.po.ExamQuestion;
import com.tianji.exam.domain.vo.ExamDetailVO;
import com.tianji.exam.mapper.ExamQuestionMapper;
import com.tianji.exam.service.IExamQuestionService;
import com.tianji.exam.service.IQuestionService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * <p>
 * 考试和问题关联表，一个考试包含学生的每个问题提交的答案 服务实现类
 * </p>
 *
 * @author caohuisheng
 * @since 2026-09-02
 */
@Service
@RequiredArgsConstructor
public class ExamQuestionServiceImpl extends ServiceImpl<ExamQuestionMapper, ExamQuestion> implements IExamQuestionService {

    private final IQuestionService questionService;

    @Override
    public List<ExamDetailVO> queryExamDetails(Long examId) {
        // 1.根据考试id查询考试作答信息
        List<ExamQuestion> list = lambdaQuery()
                .eq(ExamQuestion::getExamId, examId)
                .orderByAsc(ExamQuestion::getId)
                .list();
        // 2.查询问题列表
        List<Long> questionIds = list.stream().map(ExamQuestion::getQuestionId).collect(Collectors.toList());
        List<QuestionDTO> questions = questionService.queryQuestionByIds(questionIds);
        Map<Long, QuestionDTO> questionMap = new HashMap<>();
        if (CollUtils.isNotEmpty(questions)) {
            questionMap = questions.stream().collect(Collectors.toMap(QuestionDTO::getId, Function.identity()));
        }
        // 3.封装数据返回
        List<ExamDetailVO> vos = new ArrayList<>(list.size());
        for (ExamQuestion e : list) {
            ExamDetailVO vo = BeanUtils.copyBean(e, ExamDetailVO.class);
            vo.setQuestion(questionMap.get(e.getQuestionId()));
            vos.add(vo);
        }
        return vos;
    }
}
