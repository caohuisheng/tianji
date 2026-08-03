package com.tianji.learning.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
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
import com.tianji.common.utils.BeanUtils;
import com.tianji.common.utils.CollUtils;
import com.tianji.common.utils.StringUtils;
import com.tianji.common.utils.UserContext;
import com.tianji.learning.domain.dto.QuestionFormDTO;
import com.tianji.learning.domain.po.InteractionQuestion;
import com.tianji.learning.domain.po.InteractionReply;
import com.tianji.learning.domain.query.QuestionAdminPageQuery;
import com.tianji.learning.domain.query.QuestionPageQuery;
import com.tianji.learning.domain.vo.QuestionAdminVO;
import com.tianji.learning.domain.vo.QuestionVO;
import com.tianji.learning.enums.QuestionStatus;
import com.tianji.learning.mapper.InteractionQuestionMapper;
import com.tianji.learning.mapper.InteractionReplyMapper;
import com.tianji.learning.service.AIService;
import com.tianji.learning.service.IInteractionQuestionService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * <p>
 * 互动提问的问题表 服务实现类
 * </p>
 *
 * @author caohuisheng
 * @since 2026-07-13
 */
@Service
@RequiredArgsConstructor
public class InteractionQuestionServiceImpl extends ServiceImpl<InteractionQuestionMapper, InteractionQuestion> implements IInteractionQuestionService {

    private final InteractionReplyMapper replyMapper;
    private final UserClient userClient;
    private final CategoryCache categoryCache;
    private final CourseClient courseClient;
    private final SearchClient searchClient;
    private final CatalogueClient catalogueClient;
    private final AIService aiService;

    @Override
    public void saveQuestion(QuestionFormDTO questionDTO) {
        // 1.获取当前用户
        Long userId = UserContext.getUser();
        // 2.创建问题对象
        InteractionQuestion question = BeanUtils.copyBean(questionDTO, InteractionQuestion.class);
        question.setUserId(userId);
        // 3.保存问题
        this.save(question);
        // 4.自动生成AI回复
        aiService.autoReply(question);
    }

    @Override
    public void updateQuestion(QuestionFormDTO questionDTO, Long id) {
        // 1.判断问题是否存在
        InteractionQuestion question = getById(id);
        if(question == null){
            throw new BadRequestException("问题不存在");
        }
        // 2.判断是否为当前用户的问题
        if(!question.getUserId().equals(UserContext.getUser())){
            throw new BadRequestException("只能修改当前用户自己的问题");
        }
        // 3.更新问题
        lambdaUpdate().set(InteractionQuestion::getTitle, questionDTO.getTitle())
                .set(InteractionQuestion::getDescription, questionDTO.getDescription())
                .set(InteractionQuestion::getAnonymity, questionDTO.getAnonymity())
                .eq(InteractionQuestion::getId, id)
                .update();
    }

    @Override
    public PageDTO<QuestionVO> queryQuestionPage(QuestionPageQuery query) {
        // 1.获取当前用户
        Long userId = UserContext.getUser();
        // 2.参数校验
        Long courseId = query.getCourseId();
        Long sectionId = query.getSectionId();
        if(courseId == null && sectionId == null){
            throw new BadRequestException("课程id和小节id不能同时为空");
        }
        // 3.分页查询问题
        Page<InteractionQuestion> page = lambdaQuery().select(InteractionQuestion.class, info -> !info.getColumn().equals("description"))
                .eq(query.getOnlyMine(), InteractionQuestion::getUserId, userId)
                .eq(courseId != null, InteractionQuestion::getCourseId, courseId)
                .eq(sectionId != null, InteractionQuestion::getSectionId, sectionId)
                .eq(InteractionQuestion::getHidden, false)
                .page(query.toMpPageDefaultSortByCreateTimeDesc());
        List<InteractionQuestion> records = page.getRecords();
        if(CollUtils.isEmpty(records)){
            return PageDTO.empty(page);
        }
        // 4.查询问题对应的回答列表和用户列表
        Set<Long> userIds = new HashSet<>();
        Set<Long> replyIds = new HashSet<>();
        // 4.1.获取问题中的提问者id和最近一次回答
        for (InteractionQuestion record : records) {
            // 只查询非匿名问题
            if(!record.getAnonymity()){
                userIds.add(record.getUserId());
            }
            if (record.getLatestAnswerId() != null) {
                replyIds.add(record.getLatestAnswerId());
            }
        }
        // 4.2.根据id查询最近一次回答
        Map<Long, InteractionReply> replyMap = new HashMap<>(replyIds.size());
        if(CollUtils.isNotEmpty(replyIds)){
            List<InteractionReply> replyList = replyMapper.selectBatchIds(replyIds);
            replyMap = replyList.stream().collect(Collectors.toMap(InteractionReply::getId, e -> e));
            for (InteractionReply reply : replyList) {
                if (!reply.getAnonymity()) {
                    userIds.add(reply.getUserId());
                }
            }
        }
        // 4.3.根据id查询用户信息
        Map<Long, UserDTO> userMap = new HashMap<>(userIds.size());
        if (CollUtils.isNotEmpty(userIds)) {
            List<UserDTO> userList = userClient.queryUserByIds(userIds);
            userMap = userList.stream().collect(Collectors.toMap(UserDTO::getId, e -> e));
        }

        // 5.封装数据
        List<QuestionVO> voList = new ArrayList<>();
        for (InteractionQuestion record : records) {
            QuestionVO vo = BeanUtils.copyBean(record, QuestionVO.class);
            voList.add(vo);
            vo.setUserId(null);
            if(!record.getAnonymity()){
                UserDTO user = userMap.get(record.getUserId());
                if(user != null){
                    vo.setUserId(user.getId());
                    vo.setUserName(user.getName());
                    vo.setUserIcon(user.getIcon());
                }
            }
            if (record.getLatestAnswerId() != null) {
                InteractionReply reply = replyMap.get(record.getLatestAnswerId());
                vo.setLatestReplyContent(reply.getContent());
                if(!reply.getAnonymity()){
                    UserDTO user = userMap.get(reply.getUserId());
                    if (user != null) {
                        vo.setLatestReplyUser(user.getName());
                    }
                }
            }
        }
        return PageDTO.of(page, voList);
    }

    @Override
    public QuestionVO queryQuestionById(Long id) {
        // 1.根据id查询问题
        InteractionQuestion question = this.getById(id);
        if(question == null || question.getHidden()){
            return null;
        }
        // 2.根据id查询提问用户
        UserDTO user = null;
        if(!question.getAnonymity()){
            user = userClient.queryUserById(question.getUserId());
        }
        // 3.封装数据
        QuestionVO vo = BeanUtils.copyBean(question, QuestionVO.class);
        if (user != null) {
            vo.setUserName(user.getName());
            vo.setUserIcon(user.getIcon());
        }
        return vo;
    }

    @Override
    @Transactional
    public void deleteQuestionById(Long id) {
        // 1.根据id查询问题
        InteractionQuestion question = getById(id);
        if(question == null){
            throw new BadRequestException("问题不存在");
        }
        // 2.判断问题是否是当前用户的
        if (!Objects.equals(question.getUserId(), UserContext.getUser())){
            throw new BadRequestException("只能删除当前用户的问题");
        }
        // 3.删除问题
        this.removeById(id);
        // 4.删除问题下的所有回答和评论
        LambdaQueryWrapper<InteractionReply> qw = new LambdaQueryWrapper<>();
        qw.eq(InteractionReply::getQuestionId, id);
        // replyService.remove(qw);
        replyMapper.delete(qw);
    }

    @Override
    public PageDTO<QuestionAdminVO> queryQuestionPageAdmin(QuestionAdminPageQuery query) {
        // 1.根据课程名称查询课程id列表
        List<Long> courseIdsParam = null;
        if(StringUtils.isNotBlank(query.getCourseName())){
            courseIdsParam = searchClient.queryCoursesIdByName(query.getCourseName());
            if(CollUtils.isEmpty(courseIdsParam)){
                return PageDTO.empty(0L, 0L);
            }
        }
        // 2.分页查询问题列表
        Page<InteractionQuestion> page = lambdaQuery().in(courseIdsParam != null, InteractionQuestion::getCourseId, courseIdsParam)
                .eq(query.getStatus() != null, InteractionQuestion::getStatus, query.getStatus())
                .ge(query.getBeginTime() != null, InteractionQuestion::getCreateTime, query.getBeginTime())
                .le(query.getEndTime() != null, InteractionQuestion::getCreateTime, query.getEndTime())
                .page(query.toMpPageDefaultSortByCreateTimeDesc());
        List<InteractionQuestion> records = page.getRecords();
        // 3.根据id查询用户、课程、章节
        Set<Long> userIds = new HashSet<>();
        Set<Long> cataIds = new HashSet<>();
        Set<Long> courseIds = new HashSet<>();
        for (InteractionQuestion record : records) {
            userIds.add(record.getUserId());
            cataIds.add(record.getChapterId());
            cataIds.add(record.getSectionId());
            courseIds.add(record.getCourseId());
        }
        // 3.1.根据id查询用户
        List<UserDTO> userList = userClient.queryUserByIds(userIds);
        Map<Long, UserDTO> userMap = new HashMap<>(userList.size());
        if (CollUtils.isNotEmpty(userList)) {
            userMap = userList.stream().collect(Collectors.toMap(UserDTO::getId, Function.identity()));
        }
        // 3.2.根据id查询章节
        List<CataSimpleInfoDTO> cataList = catalogueClient.batchQueryCatalogue(cataIds);
        Map<Long, String> cataMap = new HashMap<>(cataList.size());
        if (CollUtils.isNotEmpty(cataList)) {
            cataMap = cataList.stream().collect(Collectors.toMap(CataSimpleInfoDTO::getId, CataSimpleInfoDTO::getName));
        }
        // 3.3.根据id查询课程
        List<CourseSimpleInfoDTO> courseList = courseClient.getSimpleInfoList(courseIds);
        Map<Long, CourseSimpleInfoDTO> courseMap = new HashMap<>(courseList.size());
        if (CollUtils.isNotEmpty(courseList)) {
            courseMap = courseList.stream().collect(Collectors.toMap(CourseSimpleInfoDTO::getId, Function.identity()));
        }
        // 4.封装数据
        List<QuestionAdminVO> voList = new ArrayList<>(records.size());
        for (InteractionQuestion record : records) {
            QuestionAdminVO vo = BeanUtils.copyBean(record, QuestionAdminVO.class);
            voList.add(vo);
            UserDTO user = userMap.get(record.getUserId());
            if (user != null) {
                vo.setUserName(user.getName());
                vo.setUserIcon(user.getIcon());
            }
            vo.setChapterName(cataMap.getOrDefault(record.getChapterId(), ""));
            vo.setSectionName(cataMap.getOrDefault(record.getSectionId(), ""));
            CourseSimpleInfoDTO course = courseMap.get(record.getCourseId());
            if (course != null) {
                vo.setCourseName(course.getName());
                vo.setCategoryName(categoryCache.getCategoryNames(course.getCategoryIds()));
            }
        }
        return PageDTO.of(page, voList);
    }

    @Override
    public void hiddenOrShowQuestion(Long id, Boolean hidden) {
        // 1.根据id查询问题，判断问题是否存在
        InteractionQuestion question = this.getById(id);
        if (question == null) {
            throw new BadRequestException("问题不存在");
        }
        // 2.修改问题隐藏状态
        lambdaUpdate().set(InteractionQuestion::getHidden, hidden)
                .eq(InteractionQuestion::getId, id)
                .update();
    }

    @Override
    public QuestionAdminVO queryQuestionByIdAdmin(Long id) {
        // 1.根据id查询问题
        InteractionQuestion question = getById(id);
        if (question == null) {
            throw new BadRequestException("问题不存在");
        }
        QuestionAdminVO res = BeanUtils.copyBean(question, QuestionAdminVO.class);
        // 2.查询提问者信息
        UserDTO user = userClient.queryUserById(question.getUserId());
        if (user != null) {
            res.setUserName(user.getName());
            res.setUserIcon(user.getIcon());
        }
        // 3.查询课程信息
        CourseFullInfoDTO courseInfo = courseClient.getCourseInfoById(question.getCourseId(), false, true);
        if (courseInfo != null) {
            // 3.1.课程名称信息
            res.setCourseName(courseInfo.getName());
            // 3.2.课程教师信息
            List<Long> teacherIds = courseInfo.getTeacherIds();
            List<UserDTO> teachers = userClient.queryUserByIds(teacherIds);
            if (CollUtils.isNotEmpty(teachers)) {
                res.setTeacherName(teachers.stream().map(UserDTO::getName).collect(Collectors.joining("/")));
            }
            // 3.3.课程分类信息
            res.setCategoryName(categoryCache.getCategoryNames(courseInfo.getCategoryIds()));
        }
        // 4.查询章节信息
        List<CataSimpleInfoDTO> cataList = catalogueClient.batchQueryCatalogue(List.of(question.getChapterId(), question.getSectionId()));
        Map<Long, String> cataMap = new HashMap<>(cataList.size());
        if (CollUtils.isNotEmpty(cataList)) {
            cataMap = cataList.stream().collect(Collectors.toMap(CataSimpleInfoDTO::getId, CataSimpleInfoDTO::getName));
        }
        res.setChapterName(cataMap.getOrDefault(question.getChapterId(), ""));
        res.setSectionName(cataMap.getOrDefault(question.getSectionId(), ""));
        // 5.更新问题状态为已查看
        lambdaUpdate().set(InteractionQuestion::getStatus, QuestionStatus.CHECKED)
                .eq(InteractionQuestion::getId, id)
                .update();
        return res;
    }
}
