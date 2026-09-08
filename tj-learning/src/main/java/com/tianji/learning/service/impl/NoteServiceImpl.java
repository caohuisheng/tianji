package com.tianji.learning.service.impl;

import com.baomidou.mybatisplus.extension.conditions.query.LambdaQueryChainWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.tianji.api.cache.CategoryCache;
import com.tianji.api.client.course.CatalogueClient;
import com.tianji.api.client.course.CourseClient;
import com.tianji.api.client.search.SearchClient;
import com.tianji.api.client.user.UserClient;
import com.tianji.api.dto.course.CataSimpleInfoDTO;
import com.tianji.api.dto.course.CourseFullInfoDTO;
import com.tianji.api.dto.course.CourseSimpleInfoDTO;
import com.tianji.api.dto.user.UserDTO;
import com.tianji.common.domain.dto.PageDTO;
import com.tianji.common.exceptions.BadRequestException;
import com.tianji.common.exceptions.BizIllegalException;
import com.tianji.common.utils.BeanUtils;
import com.tianji.common.utils.CollUtils;
import com.tianji.common.utils.StringUtils;
import com.tianji.common.utils.UserContext;
import com.tianji.learning.domain.dto.EditNoteDTO;
import com.tianji.learning.domain.dto.NoteDTO;
import com.tianji.learning.domain.po.Note;
import com.tianji.learning.domain.query.NotePageAdminQuery;
import com.tianji.learning.domain.query.NotePageQuery;
import com.tianji.learning.domain.vo.NoteAdminVO;
import com.tianji.learning.domain.vo.NoteVO;
import com.tianji.learning.mapper.NoteMapper;
import com.tianji.learning.service.INoteService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * <p>
 *  服务实现类
 * </p>
 *
 * @author caohuisheng
 * @since 2026-08-31
 */
@Service
@RequiredArgsConstructor
public class NoteServiceImpl extends ServiceImpl<NoteMapper, Note> implements INoteService {

    private final UserClient userClient;
    private final CourseClient courseClient;
    private final SearchClient searchClient;
    private final CatalogueClient catalogueClient;
    private final CategoryCache categoryCache;

    @Override
    public void addNode(NoteDTO noteDTO) {
        Note note = BeanUtils.copyBean(noteDTO, Note.class);
        Long userId = UserContext.getUser();
        note.setUserId(userId);
        note.setAuthorId(userId);
        save(note);
    }

    @Override
    public void gatherNote(Long noteId) {
        // 查询采集的笔记
        Note note = getById(noteId);
        if (note == null) {
            throw new BadRequestException("笔记不存在！");
        }
        // 判断笔记是否被采集过
        Long userId = UserContext.getUser();
        Integer count = lambdaQuery()
                .eq(Note::getIsGathered, true)
                .eq(Note::getGatheredNoteId, noteId)
                .eq(Note::getUserId, userId)
                .count();
        if (count > 0) {
            throw new BizIllegalException(400, "笔记已经被采集过了！");
        }
        // 将笔记的用户改成当前用户，隐私状态设为true，并设置gathered_note_id, is_gathered字段
        Note noteNew = BeanUtils.copyBean(note, Note.class);
        noteNew.setId(null);
        noteNew.setUserId(userId);
        noteNew.setIsPrivate(true);
        noteNew.setIsGathered(true);
        noteNew.setGatheredNoteId(noteId);
        noteNew.setCreateTime(null);
        noteNew.setUpdateTime(null);
        // 添加笔记
        save(noteNew);
    }

    @Override
    public void cancelGatherNote(Long noteId) {
        // 根据被采集笔记的id查询笔记
        Note note = lambdaQuery()
                .eq(Note::getGatheredNoteId, noteId)
                .eq(Note::getIsGathered, true)
                .eq(Note::getUserId, UserContext.getUser())
                .one();
        // 笔记不存在，直接返回
        if (note == null) {
            throw new BizIllegalException("当前笔记尚未被采集！");
        }
        // 删除笔记
        removeById(note.getId());
    }

    @Override
    public void editNote(Long noteId, EditNoteDTO editNoteDTO) {
        // 根据id查询笔记
        Note note = getById(noteId);
        // 笔记不存在，抛出异常
        if (note == null) {
            throw new BadRequestException("笔记不存在！");
        }
        // 更新笔记
        Note noteNew = new Note();
        noteNew.setId(noteId);
        noteNew.setContent(editNoteDTO.getContent());
        noteNew.setIsPrivate(editNoteDTO.getIsPrivate());
        updateById(noteNew);
    }

    @Override
    public void deleteNote(Long noteId) {
        // 根据id查询笔记
        Note note = getById(noteId);
        // 笔记不存在，抛出异常
        if (note == null) {
            throw new BadRequestException("笔记不存在！");
        }
        // 删除笔记
        removeById(noteId);
    }

    @Override
    public PageDTO<NoteVO> queryNotePage(NotePageQuery query) {
        Long userId = UserContext.getUser();
        // 分页查询笔记
        Page<Note> page;
        if(query.getOnlyMine()){
            page = lambdaQuery()
                    .eq(query.getCourseId() != null, Note::getCourseId, query.getCourseId())
                    .eq(query.getSectionId() != null, Note::getSectionId, query.getSectionId())
                    .eq(Note::getHidden, false)
                    .eq(Note::getUserId, userId)
                    .page(query.toMpPage("create_time", false));
        }else{
            // where hidden = false and ((user_id != current_user_id, and is_private = false) or (user_id = current_user_id, and is_gathered = false))
            LambdaQueryChainWrapper<Note> lqw = lambdaQuery()
                    .eq(Note::getHidden, false)
                    .eq(query.getCourseId() != null, Note::getCourseId, query.getCourseId())
                    .eq(query.getSectionId() != null, Note::getSectionId, query.getSectionId());
            lqw.and(e -> e.ne(Note::getUserId, userId).eq(Note::getIsPrivate, false).or()
                    .eq(Note::getUserId, userId).eq(Note::getIsGathered, false));
            page = lqw.page(query.toMpPage("create_time", false));
        }
        List<Note> records = page.getRecords();
        // 查找当前用户已经采集的笔记
        List<Note> gatheredNotes = lambdaQuery()
                .eq(Note::getUserId, userId)
                .eq(Note::getIsGathered, true)
                .list();
        Set<Long> gatheredNoteIds = gatheredNotes.stream().map(Note::getGatheredNoteId).collect(Collectors.toSet());
        // 查询笔记作者信息
        Set<Long> authorIds = records.stream().map(Note::getAuthorId).collect(Collectors.toSet());
        Map<Long, UserDTO> authorMap = new HashMap<>();
        if (!authorIds.isEmpty()) {
            List<UserDTO> authors = userClient.queryUserByIds(authorIds);
            authorMap = authors.stream().collect(Collectors.toMap(UserDTO::getId, Function.identity()));
        }
        // 封装数据返回
        List<NoteVO> res = new ArrayList<>(records.size());
        for (Note note : records) {
            NoteVO vo = BeanUtils.copyBean(note, NoteVO.class);
            UserDTO user = authorMap.get(vo.getAuthorId());
            if (user != null) {
                vo.setAuthorName(user.getName());
                vo.setAuthorIcon(user.getIcon());
            }
            vo.setGathered(note.getIsGathered() || gatheredNoteIds.contains(note.getId()));
            res.add(vo);
        }
        return PageDTO.of(page, res);
    }

    @Override
    public PageDTO<NoteAdminVO> queryNotePageAdmin(NotePageAdminQuery query) {
        // 1.分页查询笔记
        List<Long> courseIds = null;
        if (StringUtils.isNotBlank(query.getName())) {
            courseIds = searchClient.queryCoursesIdByName(query.getName());
            if(courseIds.isEmpty()){
                return PageDTO.empty(0L, 0L);
            }
        }
        Page<Note> page = lambdaQuery()
                .eq(Note::getIsPrivate, false)
                .eq(query.getHidden() != null, Note::getHidden, query.getHidden())
                .in(courseIds != null, Note::getCourseId, courseIds)
                .ge(query.getBeginTime() != null, Note::getCreateTime, query.getBeginTime())
                .le(query.getEndTime() != null, Note::getCreateTime, query.getEndTime())
                .page(query.toMpPage("create_time", false));
        List<Note> list = page.getRecords();
        if (CollUtils.isEmpty(list)) {
            return PageDTO.empty(page);
        }
        // 2.根据id查询课程、章节、作者信息
        // 查询课程信息
        Set<Long> cIds = list.stream().map(Note::getCourseId).collect(Collectors.toSet());
        Map<Long, String> courseMap = new HashMap<>();
        if (CollUtils.isNotEmpty(cIds)) {
            List<CourseSimpleInfoDTO> courses = courseClient.getSimpleInfoList(cIds);
            courseMap = courses.stream().collect(Collectors.toMap(CourseSimpleInfoDTO::getId, CourseSimpleInfoDTO::getName));
        }
        // 查询章节信息
        Set<Long> cataIds = new HashSet<>();
        for (Note note : list) {
            cataIds.add(note.getChapterId());
            cataIds.add(note.getSectionId());
        }
        Map<Long, String> cataMap = new HashMap<>();
        if (CollUtils.isNotEmpty(cataIds)) {
            List<CataSimpleInfoDTO> catas = catalogueClient.batchQueryCatalogue(cataIds);
            cataMap = catas.stream().collect(Collectors.toMap(CataSimpleInfoDTO::getId, CataSimpleInfoDTO::getName));
        }
        // 查询作者信息
        Set<Long> userIds = list.stream().map(Note::getAuthorId).collect(Collectors.toSet());
        Map<Long, String> authorMap = new HashMap<>();
        if (CollUtils.isNotEmpty(userIds)) {
            List<UserDTO> users = userClient.queryUserByIds(userIds);
            authorMap = users.stream().collect(Collectors.toMap(UserDTO::getId, UserDTO::getName, (a,b)->a));
        }
        // 3.查询采集次数信息
        List<Long> noteIds = list.stream().map(Note::getId).collect(Collectors.toList());
        List<Map<String, Object>> gatheredCount = getBaseMapper().getGatheredCount(noteIds);
        Map<Long, Integer> gatheredCountMap = gatheredCount.stream()
                .collect(Collectors.toMap(e -> Long.valueOf(e.get("id").toString()), e -> Integer.valueOf(e.get("gathered_count").toString())));
        // 4.封装数据返回
        List<NoteAdminVO> vos = new ArrayList<>(list.size());
        for (Note note : list) {
            NoteAdminVO vo = BeanUtils.copyBean(note, NoteAdminVO.class);
            vo.setCourseName(courseMap.getOrDefault(note.getCourseId(), ""));
            vo.setChapterName(cataMap.getOrDefault(note.getChapterId(), ""));
            vo.setSectionName(cataMap.getOrDefault(note.getSectionId(), ""));
            vo.setAuthorName(authorMap.getOrDefault(note.getAuthorId(), ""));
            vo.setUsedTimes(gatheredCountMap.getOrDefault(note.getId(), 0));
            vos.add(vo);
        }
        return PageDTO.of(page, vos);
    }

    @Override
    public NoteAdminVO queryNoteDetailsAdmin(Long noteId) {
        // 1.根据id查询笔记
        Note note = getById(noteId);
        if (note == null) {
            throw new BadRequestException("笔记不存在！");
        }
        NoteAdminVO res = BeanUtils.copyBean(note, NoteAdminVO.class);
        // 2.查询课程、章节、分类、作者
        // 课程
        CourseFullInfoDTO course = courseClient.getCourseInfoById(note.getCourseId(), false, false);
        if (course != null) {
            res.setCourseName(course.getName());
        }
        // 章节
        List<CataSimpleInfoDTO> catas = catalogueClient.batchQueryCatalogue(List.of(note.getChapterId(), note.getSectionId()));
        Map<Long, String> cataMap = new HashMap<>();
        if (CollUtils.isNotEmpty(catas)) {
            cataMap = catas.stream().collect(Collectors.toMap(CataSimpleInfoDTO::getId, CataSimpleInfoDTO::getName));
        }
        res.setChapterName(cataMap.getOrDefault(note.getChapterId(), ""));
        res.setSectionName(cataMap.getOrDefault(note.getSectionId(), ""));
        // 分类
        if (course != null) {
            String categoryNames = categoryCache.getCategoryNames(course.getCategoryIds());
            res.setCategoryNames(categoryNames);
        }
        // 作者
        UserDTO author = userClient.queryUserById(note.getAuthorId());
        if (author != null) {
            res.setAuthorName(author.getName());
            res.setAuthorPhone(author.getCellPhone());
        }
        // 3.查询采集人信息
        List<Note> gatheredNotes = lambdaQuery()
                .eq(Note::getIsGathered, true)
                .eq(Note::getGatheredNoteId, note.getId())
                .list();
        List<Long> gatheredUserIds = gatheredNotes.stream().map(Note::getUserId).collect(Collectors.toList());
        List<String> gatheredUsers = new ArrayList<>();
        if (CollUtils.isNotEmpty(gatheredUserIds)) {
            List<UserDTO> users = userClient.queryUserByIds(gatheredUserIds);
            gatheredUsers = users.stream().map(UserDTO::getName).collect(Collectors.toList());
        }
        res.setGathers(gatheredUsers);
        res.setUsedTimes(gatheredNotes.size());
        return res;
    }

    @Override
    public void hiddenNoteAdmin(Long noteId, Boolean hidden) {
        // 根据id查询笔记
        Note note = getById(noteId);
        if (note == null) {
            throw new BadRequestException("笔记不存在！");
        }
        // 判断笔记状态是否可以修改
        if(note.getHidden() == hidden){
            throw new BizIllegalException("笔记隐藏状态已修改为对应状态！");
        }
        // 修改笔记状态
        lambdaUpdate()
                .set(Note::getHidden, hidden)
                .eq(Note::getId, noteId)
                .update();
    }
}
