package com.tianji.exam.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.tianji.exam.domain.po.ExamQuestion;
import com.tianji.exam.domain.vo.ExamDetailVO;

import java.util.List;

/**
 * <p>
 * 考试和问题关联表，一个考试包含学生的每个问题提交的答案 服务类
 * </p>
 *
 * @author caohuisheng
 * @since 2026-09-02
 */
public interface IExamQuestionService extends IService<ExamQuestion> {

    List<ExamDetailVO> queryExamDetails(Long examId);

}
