package com.tianji.learning.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.tianji.common.domain.dto.PageDTO;
import com.tianji.learning.domain.dto.EditNoteDTO;
import com.tianji.learning.domain.dto.NoteDTO;
import com.tianji.learning.domain.po.Note;
import com.tianji.learning.domain.query.NotePageAdminQuery;
import com.tianji.learning.domain.query.NotePageQuery;
import com.tianji.learning.domain.vo.NoteAdminVO;
import com.tianji.learning.domain.vo.NoteVO;

/**
 * <p>
 *  服务类
 * </p>
 *
 * @author caohuisheng
 * @since 2026-08-31
 */
public interface INoteService extends IService<Note> {

    void addNode(NoteDTO noteDTO);

    void gatherNote(Long noteId);

    void cancelGatherNote(Long noteId);

    void editNote(Long noteId, EditNoteDTO editNoteDTO);

    void deleteNote(Long noteId);

    PageDTO<NoteVO> queryNotePage(NotePageQuery query);

    PageDTO<NoteAdminVO> queryNotePageAdmin(NotePageAdminQuery query);

    NoteAdminVO queryNoteDetailsAdmin(Long noteId);

    void hiddenNoteAdmin(Long noteId, Boolean hidden);

}
