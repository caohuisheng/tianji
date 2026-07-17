package com.tianji.learning.mq;

import com.tianji.api.dto.remark.LikedTimesDTO;
import com.tianji.learning.domain.po.InteractionReply;
import com.tianji.learning.service.IInteractionReplyService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.core.ExchangeTypes;
import org.springframework.amqp.rabbit.annotation.Exchange;
import org.springframework.amqp.rabbit.annotation.Queue;
import org.springframework.amqp.rabbit.annotation.QueueBinding;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

import static com.tianji.common.constants.MqConstants.Exchange.LIKE_RECORD_EXCHANGE;
import static com.tianji.common.constants.MqConstants.Key.QA_LIKED_TIMES_KEY;
/**
 * @author caohuisheng
 * @version 1.0.0
 * @since 2026/7/16
 */
@Component
@Slf4j
@RequiredArgsConstructor
public class LikeTimesChangeListener {

    private final IInteractionReplyService replyService;

    // @RabbitListener(bindings = @QueueBinding(
    //         value = @Queue(value = "qa.liked.times.queue", durable = "true"),
    //         exchange = @Exchange(name = LIKE_RECORD_EXCHANGE, type = ExchangeTypes.TOPIC),
    //         key = QA_LIKED_TIMES_KEY
    // ))
    // public void listenReplyLikedTimesChange(LikedTimesDTO likedTimes){
    //     log.debug("监听到回复或评论{}点赞数更新消息:{}", likedTimes.getBizId(), likedTimes.getLikedTimes());
    //     InteractionReply reply = new InteractionReply();
    //     reply.setId(likedTimes.getBizId());
    //     reply.setLikedTimes(likedTimes.getLikedTimes());
    //     replyService.updateById(reply);
    // }

    @RabbitListener(bindings = @QueueBinding(
            value = @Queue(value = "qa.liked.times.queue", durable = "true"),
            exchange = @Exchange(name = LIKE_RECORD_EXCHANGE, type = ExchangeTypes.TOPIC),
            key = QA_LIKED_TIMES_KEY
    ))
    public void listenReplyLikedTimesChange(List<LikedTimesDTO> likedTimesDTOs){
        log.debug("监听到回复或评论点赞数更新消息, size:{}", likedTimesDTOs.size());
        List<InteractionReply> list = new ArrayList<>(likedTimesDTOs.size());
        for (LikedTimesDTO likedTimesDTO : likedTimesDTOs) {
            InteractionReply reply = new InteractionReply();
            reply.setId(likedTimesDTO.getBizId());
            reply.setLikedTimes(likedTimesDTO.getLikedTimes());
            list.add(reply);
        }
        replyService.updateBatchById(list);
    }

}
