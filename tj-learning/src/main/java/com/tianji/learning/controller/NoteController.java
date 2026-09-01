package com.tianji.learning.controller;


import com.tianji.common.domain.dto.PageDTO;
import com.tianji.learning.domain.dto.EditNoteDTO;
import com.tianji.learning.domain.dto.NoteDTO;
import com.tianji.learning.domain.query.NotePageQuery;
import com.tianji.learning.domain.vo.NoteVO;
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
@RequestMapping("/notes")
@RequiredArgsConstructor
public class NoteController {

    private final INoteService noteService;

    @ApiOperation("添加笔记")
    @PostMapping
    public void addNode(@RequestBody NoteDTO noteDTO){
        noteService.addNode(noteDTO);
    }

    @ApiOperation("采集笔记")
    @PostMapping("/gathers/{noteId}")
    public void gatherNote(@PathVariable Long noteId){
        noteService.gatherNote(noteId);
    }

    @ApiOperation("取消采集笔记")
    @DeleteMapping("/gathers/{noteId}")
    public void cancelGatherNote(@PathVariable Long noteId){
        noteService.cancelGatherNote(noteId);
    }

    @ApiOperation("编辑笔记")
    @PutMapping("/{noteId}")
    public void editNote(@PathVariable Long noteId, @RequestBody EditNoteDTO editNoteDTO){
        noteService.editNote(noteId, editNoteDTO);
    }

    @ApiOperation("删除笔记")
    @DeleteMapping("/{noteId}")
    public void deleteNote(@PathVariable Long noteId){
        noteService.deleteNote(noteId);
    }

    @ApiOperation("分页查询笔记")
    @GetMapping("/page")
    public PageDTO<NoteVO> queryNotePage(NotePageQuery query){
        return noteService.queryNotePage(query);
    }

}
