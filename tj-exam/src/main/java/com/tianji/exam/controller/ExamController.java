package com.tianji.exam.controller;


import com.tianji.common.domain.dto.PageDTO;
import com.tianji.common.domain.query.PageQuery;
import com.tianji.exam.domain.dto.AddExamDTO;
import com.tianji.exam.domain.dto.CommitExamDTO;
import com.tianji.exam.domain.vo.AddExamVO;
import com.tianji.exam.domain.vo.ExamDetailVO;
import com.tianji.exam.domain.vo.ExamPageVO;
import com.tianji.exam.service.IExamQuestionService;
import com.tianji.exam.service.IExamRecordService;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * <p>
 * 考试记录 前端控制器
 * </p>
 *
 * @author caohuisheng
 * @since 2026-09-02
 */
@Api(tags = "考试相关接口")
@RestController
@RequestMapping("/exams")
@RequiredArgsConstructor
public class ExamController {

    private final IExamRecordService examRecordService;
    private final IExamQuestionService examQuestionService;

    @ApiOperation("用户查询考题信息，并开始考试")
    @PostMapping
    public AddExamVO addExamRecord(@RequestBody AddExamDTO addExamDTO){
        return examRecordService.addExamRecord(addExamDTO);
    }

    @ApiOperation("提交考试结果")
    @PostMapping("/details")
    public void commitExam(@RequestBody CommitExamDTO commitExamDTO){
        examRecordService.commitExam(commitExamDTO);
    }

    @ApiOperation("分页查询考试记录")
    @GetMapping("/page")
    public PageDTO<ExamPageVO> queryExamRecordByPage(PageQuery query){
        return examRecordService.queryExamRecordByPage(query);
    }

    @ApiOperation("查询考试记录详情")
    @GetMapping("/{examId}")
    public List<ExamDetailVO> queryExamDetails(@PathVariable Long examId){
        return examQuestionService.queryExamDetails(examId);
    }


}
