package com.tianji.learning.service.impl;

import com.tianji.common.autoconfigure.mq.RabbitMqHelper;
import com.tianji.common.constants.MqConstants;
import com.tianji.common.exceptions.BizIllegalException;
import com.tianji.common.utils.BooleanUtils;
import com.tianji.common.utils.CollUtils;
import com.tianji.common.utils.DateUtils;
import com.tianji.common.utils.UserContext;
import com.tianji.learning.constants.RedisConstants;
import com.tianji.learning.domain.vo.SignResultVO;
import com.tianji.learning.mq.message.SignInMessage;
import com.tianji.learning.service.ISignRecordService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.connection.BitFieldSubCommands;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/**
 * @author caohuisheng
 * @version 1.0.0
 * @since 2026/7/18
 */
@Service
@RequiredArgsConstructor
public class SignRecordServiceImpl implements ISignRecordService {

    private final StringRedisTemplate redisTemplate;
    private final RabbitMqHelper mqHelper;

    @Override
    public SignResultVO addSignRecord() {
        // 1.签到
        // 1.1.获取当前用户
        Long userId = UserContext.getUser();
        // 1.2.获取key
        LocalDate now = LocalDate.now();
        String key = RedisConstants.SIGN_RECORD_KEY_PREFIX + userId + now.format(DateUtils.SIGN_DATE_SUFFIX_FORMATTER);
        // 1.3.完成签到
        Boolean exists = redisTemplate.opsForValue().setBit(key, now.getDayOfMonth()-1, true);
        if(BooleanUtils.isTrue(exists)){
            throw new BizIllegalException("不允许重复签到！");
        }
        // 2.计算连续签到天数
        int signDays = countSignDays(key, now.getDayOfMonth());
        // 3.计算连续签到奖励积分
        int rewardPoints = 0;
        switch (signDays){
            case 7:
                rewardPoints = 10;
                break;
            case 14:
                rewardPoints = 20;
                break;
            case 28:
                rewardPoints = 40;
                break;
        }
        // 4.保存积分记录
        mqHelper.send(MqConstants.Exchange.LEARNING_EXCHANGE, MqConstants.Key.SIGN_IN,
                SignInMessage.of(userId, 1 + rewardPoints));
        // 5.返回结果
        SignResultVO res = new SignResultVO();
        res.setSignDays(signDays);
        res.setRewardPoints(rewardPoints);
        return res;
    }

    @Override
    public List<Integer> querySignRecord() {
        // 1.获取当前用户
        Long userId = UserContext.getUser();
        // 2.获取当月天数
        LocalDate now = LocalDate.now();
        LocalDate monthEnd = DateUtils.getMonthEnd(now);
        int dayOfMonth = monthEnd.getDayOfMonth();
        // 3.获取当月签到数据
        String key = RedisConstants.SIGN_RECORD_KEY_PREFIX + userId + now.format(DateUtils.SIGN_DATE_SUFFIX_FORMATTER);
        List<Long> list = redisTemplate.opsForValue().bitField(key, BitFieldSubCommands.create()
                .get(BitFieldSubCommands.BitFieldType.unsigned(dayOfMonth)).valueAt(0));
        if(CollUtils.isEmpty(list)){
            return CollUtils.emptyList();
        }
        // 4.封装结果返回
        int num = list.get(0).intValue();
        List<Integer> res = new ArrayList<>(dayOfMonth);
        for (int i = 0; i < dayOfMonth; i++) {
            res.add(num & 1);
            num >>>= 1;
        }
        return CollUtils.reverse(res);
    }

    private int countSignDays(String key, int dayOfMonth) {
        // 1.获取从本月第1天到今天的签到数据
        List<Long> list = redisTemplate.opsForValue().bitField(key, BitFieldSubCommands.create()
                .get(BitFieldSubCommands.BitFieldType.unsigned(dayOfMonth)).valueAt(0));
        if (CollUtils.isEmpty(list)) {
            return 0;
        }
        Long num = list.get(0);
        // 2.从今天开始向前遍历，获取连续签到天数
        int signDays = 0;
        while ((num & 1) == 1){
            signDays++;
            num >>>= 1;
        }
        return signDays;
    }

}
