package com.tianji.learning.controller;


import com.tianji.common.domain.dto.PageDTO;
import com.tianji.learning.domain.query.QuestionAdminPageQuery;
import com.tianji.learning.domain.vo.QuestionAdminVO;
import com.tianji.learning.service.IInteractionQuestionService;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import io.swagger.annotations.ApiParam;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

/**
 * <p>
 * 互动提问的问题表 前端控制器(管理端)
 * </p>
 *
 * @author caohuisheng
 * @since 2026-07-14
 */
@Api(tags = "问题相关接口")
@RestController
@RequestMapping("/admin/questions")
@RequiredArgsConstructor
public class InteractionQuestionAdminController {

    private final IInteractionQuestionService questionService;

    @ApiOperation("分页查询问题（管理端）")
    @GetMapping("/page")
    public PageDTO<QuestionAdminVO> queryQuestionPageAdmin(QuestionAdminPageQuery query){
        return questionService.queryQuestionPageAdmin(query);
    }

    @ApiOperation("隐藏或显示问题（管理端）")
    @PutMapping("/{id}/hidden/{hidden}")
    public void hiddenOrShowQuestion(@ApiParam("问题id") @PathVariable Long id, @ApiParam("是否隐藏") @PathVariable Boolean hidden){
        questionService.hiddenOrShowQuestion(id, hidden);
    }

    @ApiOperation("根据id查询问题详情（管理端）")
    @GetMapping("/{id}")
    public QuestionAdminVO queryQuestionById(@ApiParam("问题id") @PathVariable Long id){
        return questionService.queryQuestionByIdAdmin(id);
    }

}
