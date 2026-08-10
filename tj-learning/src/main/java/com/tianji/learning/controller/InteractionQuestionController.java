package com.tianji.learning.controller;


import com.tianji.common.domain.dto.PageDTO;
import com.tianji.learning.domain.dto.QuestionFormDTO;
import com.tianji.learning.domain.po.InteractionQuestion;
import com.tianji.learning.domain.query.QuestionPageQuery;
import com.tianji.learning.domain.vo.QuestionVO;
import com.tianji.learning.service.AIService;
import com.tianji.learning.service.IInteractionQuestionService;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import io.swagger.annotations.ApiParam;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import javax.validation.Valid;

/**
 * <p>
 * 互动提问的问题表 前端控制器
 * </p>
 *
 * @author caohuisheng
 * @since 2026-07-13
 */
@Api(tags = "问题相关接口")
@RestController
@RequestMapping("/questions")
@RequiredArgsConstructor
public class InteractionQuestionController {

    private final IInteractionQuestionService questionService;
    private final AIService aiService;

    @ApiOperation("新增问题")
    @PostMapping
    public void saveQuestion(@RequestBody @Valid QuestionFormDTO questionDTO){
        InteractionQuestion question = questionService.saveQuestion(questionDTO);
        aiService.autoReply(question);
    }

    @ApiOperation("修改问题")
    @PutMapping("/{id}")
    public void updateQuestion(@RequestBody QuestionFormDTO questionDTO, @PathVariable Long id){
        questionService.updateQuestion(questionDTO, id);
    }

    @ApiOperation("分页查询问题")
    @GetMapping("/page")
    public PageDTO<QuestionVO> queryQuestionPage(QuestionPageQuery query){
        return questionService.queryQuestionPage(query);
    }

    @ApiOperation("根据id查询问题")
    @GetMapping("/{id}")
    public QuestionVO queryQuestionById(@ApiParam(value = "问题id", example = "1") @PathVariable Long id){
        return questionService.queryQuestionById(id);
    }

    @ApiOperation("根据id删除问题")
    @DeleteMapping("/{id}")
    public void deleteQuestionById(@ApiParam(value = "问题id", example = "1") @PathVariable Long id){
        questionService.deleteQuestionById(id);
    }

}
