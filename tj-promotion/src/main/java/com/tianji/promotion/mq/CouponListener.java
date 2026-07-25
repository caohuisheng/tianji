package com.tianji.promotion.mq;

import com.tianji.common.constants.MqConstants;
import com.tianji.promotion.domain.dto.UserCouponDTO;
import com.tianji.promotion.service.IUserCouponServiceRedis;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.core.ExchangeTypes;
import org.springframework.amqp.rabbit.annotation.Exchange;
import org.springframework.amqp.rabbit.annotation.Queue;
import org.springframework.amqp.rabbit.annotation.QueueBinding;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

/**
 * @author caohuisheng
 * @version 1.0.0
 * @since 2026/7/25
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class CouponListener {

    private final IUserCouponServiceRedis userCouponService;

    @RabbitListener(bindings = @QueueBinding(
            value = @Queue(value = "coupon.receive.queue", durable = "true"),
            exchange = @Exchange(name = MqConstants.Exchange.PROMOTION_EXCHANGE, type = ExchangeTypes.TOPIC),
            key = MqConstants.Key.COUPON_RECEIVE_KEY
    ))
    public void listenReceiveMessage(UserCouponDTO dto){
        log.debug("监听到领取优惠券消息, couponId:{}, userId:{}", dto.getCouponId(), dto.getUserId());
        userCouponService.checkAndSaveUserCoupon(dto);
    }

}
