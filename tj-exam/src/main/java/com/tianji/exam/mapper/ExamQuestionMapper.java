package com.tianji.exam.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.tianji.exam.domain.po.ExamQuestion;

/**
 * <p>
 * 考试和问题关联表，一个考试包含学生的每个问题提交的答案 Mapper 接口
 * </p>
 *
 * @author caohuisheng
 * @since 2026-09-02
 */
public interface ExamQuestionMapper extends BaseMapper<ExamQuestion> {

}
