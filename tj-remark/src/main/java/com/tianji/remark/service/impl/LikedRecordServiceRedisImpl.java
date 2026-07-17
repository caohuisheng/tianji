package com.tianji.remark.service.impl;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.tianji.api.dto.remark.LikedTimesDTO;
import com.tianji.common.autoconfigure.mq.RabbitMqHelper;
import com.tianji.common.utils.CollUtils;
import com.tianji.common.utils.StringUtils;
import com.tianji.common.utils.UserContext;
import com.tianji.remark.constants.RedisConstants;
import com.tianji.remark.domain.dto.LikeRecordFormDTO;
import com.tianji.remark.domain.po.LikedRecord;
import com.tianji.remark.mapper.LikedRecordMapper;
import com.tianji.remark.service.ILikedRecordRedisService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.connection.StringRedisConnection;
import org.springframework.data.redis.core.RedisCallback;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ZSetOperations;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

import static com.tianji.common.constants.MqConstants.Exchange.LIKE_RECORD_EXCHANGE;
import static com.tianji.common.constants.MqConstants.Key.LIKED_TIMES_KEY_TEMPLATE;

/**
 * <p>
 * 点赞记录表 服务实现类
 * </p>
 *
 * @author caohuisheng
 * @since 2026-07-16
 */
@Service
@RequiredArgsConstructor
public class LikedRecordServiceRedisImpl extends ServiceImpl<LikedRecordMapper, LikedRecord> implements ILikedRecordRedisService {

    private final RabbitMqHelper mqHelper;
    private final StringRedisTemplate redisTemplate;

    @Override
    public void saveLikedRecord(LikeRecordFormDTO formDTO) {
        // 1.执行点赞或取消点赞操作
        boolean success = formDTO.getLiked() ? like(formDTO) : unLike(formDTO);
        // 2.判断是否成功
        if(!success){
            // 2.1.未成功，直接返回
            return;
        }
        // 2.2.成功
        // 3.统计点赞数
        Long likedTimes = redisTemplate.opsForSet().size(RedisConstants.LIKE_BIZ_KEY_PREFIX + formDTO.getBizId());
        // 4.缓存点赞总数到redis
        redisTemplate.opsForZSet().add(RedisConstants.LIKES_TIMES_KEY_PREFIX + formDTO.getBizType(),
                formDTO.getBizId().toString(), likedTimes);
    }

    @Override
    public Set<Long> isBizLiked(List<Long> bizIds) {
        // 1.获取登录用户id
        Long userId = UserContext.getUser();
        // 2.查询点赞状态
        List<Object> objects = redisTemplate.executePipelined((RedisCallback<Object>) connection -> {
            StringRedisConnection src = (StringRedisConnection) connection;
            for (Long bizId : bizIds) {
                String key = RedisConstants.LIKE_BIZ_KEY_PREFIX + bizId;
                src.sIsMember(key, userId.toString());
            }
            return null;
        });
        // 3.返回结果
        return IntStream.range(0, objects.size())
                .filter(i -> (boolean)objects.get(i))
                .mapToObj(bizIds::get)
                .collect(Collectors.toSet());
    }

    @Override
    public void checkLikedTimes(String bizType, Integer bizBatchSize) {
        // 1.读取并删除redis中的点赞总数数据
        Set<ZSetOperations.TypedTuple<String>> tuples = redisTemplate.opsForZSet().popMin(RedisConstants.LIKES_TIMES_KEY_PREFIX + bizType, bizBatchSize);
        if (CollUtils.isEmpty(tuples)) {
            return;
        }
        // 2.转换数据
        List<LikedTimesDTO> list = new ArrayList<>(tuples.size());
        for (ZSetOperations.TypedTuple<String> tuple : tuples) {
            if(tuple.getValue() == null || tuple.getScore() == null){
                continue;
            }
            Long bizId = Long.valueOf(tuple.getValue());
            int likedTimes = tuple.getScore().intValue();
            list.add(LikedTimesDTO.of(bizId, likedTimes));
        }
        // 3.发送消息到mq
        mqHelper.send(LIKE_RECORD_EXCHANGE,
                StringUtils.format(LIKED_TIMES_KEY_TEMPLATE, bizType), list);
    }

    private boolean like(LikeRecordFormDTO formDTO) {
        // 1.获取登录用户id
        Long userId = UserContext.getUser();
        // 2.获取key
        String key = RedisConstants.LIKE_BIZ_KEY_PREFIX + formDTO.getBizId();
        // 3.执行sadd命令添加用户到集合中
        Long result = redisTemplate.opsForSet().add(key, userId.toString());
        return result != null && result > 0;
    }

    private boolean unLike(LikeRecordFormDTO formDTO) {
        // 1.获取登录用户id
        Long userId = UserContext.getUser();
        // 2.获取key
        String key = RedisConstants.LIKE_BIZ_KEY_PREFIX + formDTO.getBizId();
        // 3.执行sadd命令删除用户
        Long result = redisTemplate.opsForSet().remove(key, userId.toString());
        return result != null && result > 0;
    }

}
