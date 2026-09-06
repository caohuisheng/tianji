package com.tianji.exam.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.tianji.common.domain.dto.PageDTO;
import com.tianji.common.domain.query.PageQuery;
import com.tianji.exam.domain.dto.AddExamDTO;
import com.tianji.exam.domain.dto.CommitExamDTO;
import com.tianji.exam.domain.po.ExamRecord;
import com.tianji.exam.domain.vo.AddExamVO;
import com.tianji.exam.domain.vo.ExamPageVO;

/**
 * <p>
 * 考试记录 服务类
 * </p>
 *
 * @author caohuisheng
 * @since 2026-09-02
 */
public interface IExamRecordService extends IService<ExamRecord> {

    AddExamVO addExamRecord(AddExamDTO addExamDTO);

    void commitExam(CommitExamDTO commitExamDTO);

    PageDTO<ExamPageVO> queryExamRecordByPage(PageQuery query);

}
