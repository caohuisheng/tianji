package com.tianji.learning.controller;


import com.tianji.common.domain.dto.PageDTO;
import com.tianji.learning.domain.query.ReplyPageQuery;
import com.tianji.learning.domain.vo.ReplyVO;
import com.tianji.learning.service.IInteractionReplyService;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

/**
 * <p>
 * 互动问题的回答或评论 前端控制器
 * </p>
 *
 * @author caohuisheng
 * @since 2026-07-13
 */
@RestController
@RequestMapping("/admin/replies")
@RequiredArgsConstructor
@Api(tags = "回答或评论相关接口")
public class InteractionReplyAdminController {

    private final IInteractionReplyService replyService;

    @ApiOperation("分页查询回答或评论（管理端）")
    @GetMapping("/page")
    public PageDTO<ReplyVO> queryReplyPageAdmin(ReplyPageQuery query){
        return replyService.queryReplyPageAdmin(query);
    }

    @ApiOperation("显示或隐藏评论（管理端）")
    @PutMapping("/{id}/hidden/{hidden}")
    public void hiddenReplyAdmin(@PathVariable Long id, @PathVariable Boolean hidden){
        replyService.hiddenReplyAdmin(id, hidden);
    }

}
