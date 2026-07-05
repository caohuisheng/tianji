package com.tianji.learning.service.impl;

import ch.qos.logback.classic.Logger;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.extension.conditions.query.LambdaQueryChainWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.tianji.api.client.course.CatalogueClient;
import com.tianji.api.client.course.CourseClient;
import com.tianji.api.dto.course.CataSimpleInfoDTO;
import com.tianji.api.dto.course.CourseFullInfoDTO;
import com.tianji.api.dto.course.CourseSimpleInfoDTO;
import com.tianji.common.domain.dto.PageDTO;
import com.tianji.common.domain.query.PageQuery;
import com.tianji.common.exceptions.BadRequestException;
import com.tianji.common.utils.BeanUtils;
import com.tianji.common.utils.CollUtils;
import com.tianji.common.utils.UserContext;
import com.tianji.learning.domain.po.LearningLesson;
import com.tianji.learning.domain.vo.LearningLessonVO;
import com.tianji.learning.enums.LessonStatus;
import com.tianji.learning.mapper.LearningLessonMapper;
import com.tianji.learning.service.ILearningLessonService;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * <p>
 * 学生课表 服务实现类
 * </p>
 *
 * @author caohuisheng
 * @since 2026-07-03
 */
@Service
@RequiredArgsConstructor
public class LearningLessonServiceImpl extends ServiceImpl<LearningLessonMapper, LearningLesson> implements ILearningLessonService {

    private final CourseClient courseClient;
    private final CatalogueClient catalogueClient;

    @Override
    @Transactional
    public void addUserLessons(Long userId, List<Long> courseIds) {
        // 1.查询课程信息
        List<CourseSimpleInfoDTO> cInfoList = courseClient.getSimpleInfoList(courseIds);
        if(CollUtils.isEmpty(cInfoList)){
            log.error("课程信息不存在，无法添加到课程表");
            return;
        }
        // 2.创建LearningLesson列表
        List<LearningLesson> list = new ArrayList<>(cInfoList.size());
        for (CourseSimpleInfoDTO courseInfo : cInfoList) {
            LearningLesson lesson = new LearningLesson();
            lesson.setUserId(userId);
            lesson.setCourseId(courseInfo.getId());
            Integer validDuration = courseInfo.getValidDuration();
            if (validDuration != null && validDuration > 0) {
                LocalDateTime expireTime = LocalDateTime.now().plusMonths(validDuration);
                lesson.setExpireTime(expireTime);
            }
            list.add(lesson);
        }
        // 3.批量新增
        saveBatch(list);
    }

    @Override
    public PageDTO<LearningLessonVO> queryMyLessons(PageQuery query) {
        // 1.获取当前用户
        Long userId = UserContext.getUser();
        // 2.查询当前用户学习的课程
        Page<LearningLesson> page = lambdaQuery().eq(LearningLesson::getUserId, userId)
                .page(query.toMpPage("latest_learn_time", false));
        List<LearningLesson> records = page.getRecords();
        // 3.查询课程对应的课程信息
        List<Long> cIds = records.stream().map(LearningLesson::getCourseId).collect(Collectors.toList());
        List<CourseSimpleInfoDTO> courseList = courseClient.getSimpleInfoList(cIds);
        Map<Long, CourseSimpleInfoDTO> courseMap = courseList.stream().collect(Collectors.toMap(CourseSimpleInfoDTO::getId, a -> a));
        // 4.封装数据
        List<LearningLessonVO> list = new ArrayList<>();
        for (LearningLesson r : records) {
            LearningLessonVO vo = BeanUtils.copyBean(r, LearningLessonVO.class);
            CourseSimpleInfoDTO course = courseMap.get(vo.getCourseId());
            vo.setCourseName(course.getName());
            vo.setCourseCoverUrl(course.getCoverUrl());
            vo.setSections(course.getSectionNum());
            list.add(vo);
        }

        return PageDTO.of(page, list);
    }

    @Override
    public LearningLessonVO queryMyCurrentLesson() {
        // 1.获取当前用户
        Long userId = UserContext.getUser();
        // 2.查询正在学习的课程
        LearningLesson currentLesson = lambdaQuery().eq(LearningLesson::getUserId, userId)
                .eq(LearningLesson::getStatus, LessonStatus.LEARNING.getValue())
                .orderByDesc(LearningLesson::getLatestLearnTime)
                .last("limit 1")
                .one();
        LearningLessonVO res = BeanUtils.copyBean(currentLesson, LearningLessonVO.class);
        // 3.查询课程信息
        CourseFullInfoDTO cInfo = courseClient.getCourseInfoById(currentLesson.getCourseId(), false, false);
        if(cInfo == null){
            throw new BadRequestException("课程不存在");
        }
        res.setCourseName(cInfo.getName());
        res.setCourseCoverUrl(cInfo.getCoverUrl());
        res.setSections(cInfo.getSectionNum());
        // 4.查询课表中课程总数
        Integer courseAmount = lambdaQuery().eq(LearningLesson::getUserId, userId).count();
        res.setCourseAmount(courseAmount);
        // 5.查询最近学习的章节
        List<CataSimpleInfoDTO> cataInfoList = catalogueClient.batchQueryCatalogue(Collections.singletonList(currentLesson.getLatestSectionId()));
        if(CollUtils.isNotEmpty(cataInfoList)){
            CataSimpleInfoDTO cataInfo = cataInfoList.get(0);
            res.setLatestSectionIndex(cataInfo.getCIndex());
            res.setLatestSectionName(cataInfo.getName());
        }

        return res;
    }

    @Override
    public void deleteCourseFromLesson(Long courseId) {
        if(courseId == null){
            throw new BadRequestException("课程id为空");
        }
        Long userId = UserContext.getUser();
        LambdaQueryWrapper<LearningLesson> qw = new QueryWrapper<LearningLesson>().lambda().eq(LearningLesson::getUserId, userId)
                .eq(LearningLesson::getCourseId, courseId);
        this.remove(qw);
    }

    @Override
    public Long isLessonValid(Long courseId) {
        // 1.检查课表中是否存在当前课程
        Long userId = UserContext.getUser();
        LambdaQueryWrapper<LearningLesson> qw = new QueryWrapper<LearningLesson>().lambda().eq(LearningLesson::getUserId, userId)
                .eq(LearningLesson::getCourseId, courseId);
        LearningLesson lesson = this.getOne(qw);
        if(lesson == null){
            return null;
        }
        // 2.检查当前课程是否过期
        if(lesson.getExpireTime().isBefore(LocalDateTime.now())){
            return null;
        }
        return lesson.getCourseId();
    }

    @Override
    public LearningLessonVO queryLessonByCourseId(Long courseId) {
        Long userId = UserContext.getUser();
        LambdaQueryWrapper<LearningLesson> qw = new QueryWrapper<LearningLesson>().lambda().eq(LearningLesson::getUserId, userId)
                .eq(LearningLesson::getCourseId, courseId);
        LearningLesson lesson = this.getOne(qw);
        if(lesson == null){
            return null;
        }

        LearningLessonVO res = new LearningLessonVO();
        res.setId(lesson.getId());
        res.setCourseId(lesson.getCourseId());
        res.setStatus(lesson.getStatus());
        res.setLearnedSections(lesson.getLearnedSections());
        res.setCreateTime(lesson.getCreateTime());
        res.setExpireTime(lesson.getExpireTime());
        res.setPlanStatus(lesson.getPlanStatus());
        return res;
    }

    @Override
    public Integer countLearningLessonByCourse(Long courseId) {
        LambdaQueryWrapper<LearningLesson> qw = new QueryWrapper<LearningLesson>().lambda().eq(LearningLesson::getCourseId, courseId);
        return this.count(qw);
    }

    @Override
    public LearningLesson queryByUserAndCourseId(Long userId, Long courseId) {
        return lambdaQuery().eq(LearningLesson::getUserId, userId)
                .eq(LearningLesson::getCourseId, courseId).one();
    }
}
