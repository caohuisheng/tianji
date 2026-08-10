package com.tianji.learning.service.impl;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.tianji.api.client.remark.RemarkClient;
import com.tianji.api.client.user.UserClient;
import com.tianji.api.dto.user.UserDTO;
import com.tianji.common.autoconfigure.mq.RabbitMqHelper;
import com.tianji.common.constants.MqConstants;
import com.tianji.common.domain.dto.PageDTO;
import com.tianji.common.exceptions.BadRequestException;
import com.tianji.common.utils.BeanUtils;
import com.tianji.common.utils.BooleanUtils;
import com.tianji.common.utils.CollUtils;
import com.tianji.common.utils.UserContext;
import com.tianji.learning.domain.dto.ReplyDTO;
import com.tianji.learning.domain.po.InteractionQuestion;
import com.tianji.learning.domain.po.InteractionReply;
import com.tianji.learning.domain.query.ReplyPageQuery;
import com.tianji.learning.domain.vo.ReplyVO;
import com.tianji.learning.enums.QuestionStatus;
import com.tianji.learning.mapper.InteractionReplyMapper;
import com.tianji.learning.service.IInteractionQuestionService;
import com.tianji.learning.service.IInteractionReplyService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * <p>
 * 互动问题的回答或评论 服务实现类
 * </p>
 *
 * @author caohuisheng
 * @since 2026-07-13
 */
@Service
@RequiredArgsConstructor
public class InteractionReplyServiceImpl extends ServiceImpl<InteractionReplyMapper, InteractionReply> implements IInteractionReplyService {

    private final IInteractionQuestionService questionService;
    private final UserClient userClient;
    private final RemarkClient remarkClient;
    private final RabbitMqHelper mqHelper;

    @Override
    @Transactional
    public void saveReply(ReplyDTO replyDTO) {
        // 1.获取当前用户
        Long userId = UserContext.getUser();
        if (replyDTO.getUserId() != null) {
            userId = replyDTO.getUserId();
        }
        // 2.保存回复或评论
        InteractionReply reply = BeanUtils.copyBean(replyDTO, InteractionReply.class);
        reply.setUserId(userId);
        this.save(reply);
        // 2.判断是否是回答
        Long answerId = replyDTO.getAnswerId();
        if (answerId == null) {
            // 2.1.是，修改问题表最近一次回答id，累加问题表回答次数
            Long questionId = replyDTO.getQuestionId();
            InteractionQuestion question = questionService.getById(questionId);
            if(question == null){
                throw new BadRequestException("问题不存在");
            }
            questionService.lambdaUpdate().set(InteractionQuestion::getLatestAnswerId, reply.getId())
                    .setSql("answer_times = answer_times+1")
                    .eq(InteractionQuestion::getId, questionId)
                    .update();
            // 2.2.添加积分记录
            mqHelper.send(MqConstants.Exchange.LEARNING_EXCHANGE, MqConstants.Key.WRITE_REPLY, userId);
        }else{
            // 2.2.不是，累加回答下评论次数
            InteractionReply answer = this.getById(answerId);
            if (answer == null) {
                throw new BadRequestException("回答不存在");
            }
            lambdaUpdate().setSql("reply_times = reply_times + 1")
                    .eq(InteractionReply::getId, answerId)
                    .update();
        }
        // 3.判断是否是学生提交
        if (BooleanUtils.isTrue(replyDTO.getIsStudent())) {
            // 3.1.是，修改问题状态为未查看
            Long questionId = replyDTO.getQuestionId();
            InteractionQuestion question = questionService.getById(questionId);
            if(question == null){
                throw new BadRequestException("问题不存在");
            }
            questionService.lambdaUpdate().set(InteractionQuestion::getStatus, QuestionStatus.UN_CHECK)
                    .eq(InteractionQuestion::getId, questionId)
                    .update();
        }
    }

    @Override
    public PageDTO<ReplyVO> queryReplyPage(ReplyPageQuery query) {
        return queryReplyPageCommon(query, false);
    }

    /**
     * 分页查询回答或评论（通用）
     * @param query 分页参数
     * @param isAdmin 是否是管理端
     * @return com.tianji.common.domain.dto.PageDTO
     */
    private PageDTO<ReplyVO> queryReplyPageCommon(ReplyPageQuery query, boolean isAdmin) {
        // 1.分页查询回复或评论
        Long questionId = query.getQuestionId();
        Long answerId = query.getAnswerId();
        boolean isAnswer = answerId == null; // 是否是回答
        Page<InteractionReply> page = lambdaQuery()
                .eq(isAnswer, InteractionReply::getQuestionId, questionId)
                .eq(isAnswer, InteractionReply::getAnswerId, 0)
                .eq(!isAnswer, InteractionReply::getAnswerId, answerId)
                .eq(!isAdmin, InteractionReply::getHidden, false)
                .page(query.toMpPage("liked_times", false));
        List<InteractionReply> records = page.getRecords();
        // 2.根据id查询回复者信息
        Set<Long> userSet = new HashSet<>();
        for (InteractionReply record : records) {
            if (!record.getAnonymity() || isAdmin) {
                userSet.add(record.getUserId());
            }
            if(record.getTargetUserId() != null){
                userSet.add(record.getTargetUserId());
            }
        }
        List<UserDTO> userList = userClient.queryUserByIds(userSet);
        Map<Long, UserDTO> userMap = new HashMap<>(userList.size());
        if (CollUtils.isNotEmpty(userList)) {
            userMap = userList.stream().collect(Collectors.toMap(UserDTO::getId, Function.identity()));
        }
        // 3.查询评论的点赞数量
        List<Long> bizIds = records.stream().map(InteractionReply::getId).collect(Collectors.toList());
        Set<Long> bizIdsLiked = remarkClient.isBizLiked(bizIds);
        // 4.封装数据
        List<ReplyVO> voList = new ArrayList<>(records.size());
        for (InteractionReply record : records) {
            ReplyVO vo = BeanUtils.copyBean(record, ReplyVO.class);
            voList.add(vo);
            if (!record.getAnonymity() || isAdmin) {
                UserDTO user = userMap.get(record.getUserId());
                if (user != null) {
                    vo.setUserName(user.getName());
                    vo.setUserIcon(user.getIcon());
                }
            }
            if(record.getTargetUserId() != null){
                UserDTO user = userMap.get(record.getTargetUserId());
                if (user != null) {
                    vo.setTargetUserName(user.getName());
                }
            }
            vo.setLiked(bizIdsLiked.contains(record.getId()));
        }
        return PageDTO.of(page, voList);
    }

    @Override
    public PageDTO<ReplyVO> queryReplyPageAdmin(ReplyPageQuery query) {
        return queryReplyPageCommon(query, true);
    }

    @Override
    public void hiddenReplyAdmin(Long id, Boolean hidden) {
        // 1.查询回答或评论
        InteractionReply reply = this.getById(id);
        if (reply == null) {
            throw new BadRequestException("回复或评论不存在");
        }
        // 2.修改隐藏状态
        lambdaUpdate().set(InteractionReply::getHidden, hidden)
                .eq(InteractionReply::getId, id)
                .update();
        // 3.判断是否是回答，是则回答下的评论也要隐藏
        if(hidden && reply.getAnswerId() == 0){
            lambdaUpdate().set(InteractionReply::getHidden, hidden)
                    .eq(InteractionReply::getAnswerId, id)
                    .update();
        }
    }
}
