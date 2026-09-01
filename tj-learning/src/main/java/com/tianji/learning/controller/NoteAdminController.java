package com.tianji.learning.controller;


import com.tianji.common.domain.dto.PageDTO;
import com.tianji.learning.domain.query.NotePageAdminQuery;
import com.tianji.learning.domain.vo.NoteAdminVO;
import com.tianji.learning.service.INoteService;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

/**
 * <p>
 *  前端控制器
 * </p>
 *
 * @author caohuisheng
 * @since 2026-08-31
 */
@Api(tags = "学习笔记相关接口")
@RestController
@RequestMapping("/admin/notes")
@RequiredArgsConstructor
public class NoteAdminController {

    private final INoteService noteService;

    @ApiOperation("分页查询笔记（管理端）")
    @GetMapping("/page")
    public PageDTO<NoteAdminVO> queryNotePageAdmin(NotePageAdminQuery query){
        return noteService.queryNotePageAdmin(query);
    }

    @ApiOperation("查询笔记详情（管理端）")
    @GetMapping("/{noteId}")
    public NoteAdminVO queryNoteDetailsAdmin(@PathVariable Long noteId){
        return noteService.queryNoteDetailsAdmin(noteId);
    }

    @ApiOperation("隐藏或显示笔记（管理端）")
    @PutMapping("/{noteId}/hidden/{hidden}")
    public void hiddenNoteAdmin(@PathVariable Long noteId, @PathVariable Boolean hidden){
        noteService.hiddenNoteAdmin(noteId, hidden);
    }

}
