package com.tianji.learning.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.tianji.common.utils.DateUtils;
import com.tianji.common.utils.UserContext;
import com.tianji.learning.constants.RedisConstants;
import com.tianji.learning.domain.enums.PointsRecordType;
import com.tianji.learning.domain.po.PointsRecord;
import com.tianji.learning.domain.vo.PointsStatisticsVO;
import com.tianji.learning.mapper.PointsRecordMapper;
import com.tianji.learning.service.IPointsRecordService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * <p>
 * 学习积分记录，每个月底清零 服务实现类
 * </p>
 *
 * @author caohuisheng
 * @since 2026-07-18
 */
@Service
@RequiredArgsConstructor
public class PointsRecordServiceImpl extends ServiceImpl<PointsRecordMapper, PointsRecord> implements IPointsRecordService {

    private final StringRedisTemplate redisTemplate;

    @Override
    public void addPointsRecord(Long userId, Integer points, PointsRecordType pointsType) {
        // 1.判断是否有积分上限
        int maxPoints = pointsType.getMaxPoints();
        LocalDateTime now = LocalDateTime.now();
        int realPoints = points;
        if(maxPoints > 0) {
            // 2.有，需要判断是否超过上限
            // 2.1.查询今日已得积分
            LocalDateTime begin = DateUtils.getDayStartTime(now);
            LocalDateTime end = DateUtils.getDayEndTime(now);
            int totalPointsToday = querySumPointsToday(userId, pointsType, begin, end);
            // 2.2.判断是否超出积分上限
            if(totalPointsToday >= maxPoints){
                // 2.3.超出，直接返回
                return;
            }
            // 2.4.未超出，保存积分记录
            if(totalPointsToday + points > maxPoints){
                realPoints = maxPoints - totalPointsToday;
            }
        }
        // 3.没有，直接保存积分记录
        PointsRecord p = new PointsRecord();
        p.setUserId(userId);
        p.setType(pointsType);
        p.setPoints(realPoints);
        this.save(p);
        // 4.保存总积分到redis
        String key = RedisConstants.POINTS_BOARD_KEY_PREFIX + now.format(DateUtils.POINTS_BOARD_SUFFIX_FORMATTER);
        redisTemplate.opsForZSet().incrementScore(key, userId.toString(), realPoints);
    }

    @Override
    public List<PointsStatisticsVO> queryMyPointsToday() {
        // 1.获取当前用户
        Long userId = UserContext.getUser();
        // 2.查询今日总积分，根据类型分组
        LocalDateTime now = LocalDateTime.now();
        LocalDateTime begin = DateUtils.getDayStartTime(now);
        LocalDateTime end = DateUtils.getDayEndTime(now);
        QueryWrapper<PointsRecord> qw = new QueryWrapper<>();
        qw.lambda().eq(PointsRecord::getUserId, userId)
                .between(PointsRecord::getCreateTime, begin, end);
        List<PointsRecord> list = getBaseMapper().querySumPointsToday(qw);
        // 3.封装结果
        List<PointsStatisticsVO> res = new ArrayList<>(list.size());
        for (PointsRecord p : list) {
            PointsStatisticsVO vo = new PointsStatisticsVO();
            vo.setType(p.getType().getDesc());
            vo.setPoints(p.getPoints());
            vo.setMaxPoints(p.getType().getMaxPoints());
            res.add(vo);
        }
        return res;
    }

    private int querySumPointsToday(Long userId, PointsRecordType type, LocalDateTime begin, LocalDateTime end) {
        QueryWrapper<PointsRecord> qw = new QueryWrapper<>();
        qw.lambda().eq(PointsRecord::getUserId, userId)
                .eq(PointsRecord::getType, type)
                .between(PointsRecord::getCreateTime, begin, end);
        Integer sum = getBaseMapper().querySumPointsTodayByType(qw);
        return sum == null ? 0 : sum;
    }


}
