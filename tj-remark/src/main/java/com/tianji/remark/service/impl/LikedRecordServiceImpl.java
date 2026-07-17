package com.tianji.remark.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.tianji.api.dto.remark.LikedTimesDTO;
import com.tianji.common.autoconfigure.mq.RabbitMqHelper;
import com.tianji.common.utils.StringUtils;
import com.tianji.common.utils.UserContext;
import com.tianji.remark.domain.dto.LikeRecordFormDTO;
import com.tianji.remark.domain.po.LikedRecord;
import com.tianji.remark.mapper.LikedRecordMapper;
import com.tianji.remark.service.ILikedRecordService;
import lombok.RequiredArgsConstructor;

import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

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
// @Service
@RequiredArgsConstructor
public class LikedRecordServiceImpl extends ServiceImpl<LikedRecordMapper, LikedRecord> implements ILikedRecordService {

    private final RabbitMqHelper mqHelper;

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
        Integer count = lambdaQuery()
                .eq(LikedRecord::getBizId, formDTO.getBizId())
                .count();
        // 4.mq通知业务方
        mqHelper.send(LIKE_RECORD_EXCHANGE,
                StringUtils.format(LIKED_TIMES_KEY_TEMPLATE, formDTO.getBizType()),
                LikedTimesDTO.of(formDTO.getBizId(), count));
    }

    @Override
    public Set<Long> isBizLiked(List<Long> bizIds) {
        Long userId = UserContext.getUser();
        List<LikedRecord> list = lambdaQuery()
                .in(LikedRecord::getBizId, bizIds)
                .eq(LikedRecord::getUserId, userId)
                .list();
        return list.stream().map(LikedRecord::getBizId).collect(Collectors.toSet());
    }

    private boolean like(LikeRecordFormDTO formDTO) {
        // 1.判断是否点过赞
        Integer count = lambdaQuery().eq(LikedRecord::getBizId, formDTO.getBizId()).count();
        if (count > 0) {
            // 1.1.是，结束
            return false;
        }
        // 1.2.否，新增点赞记录
        LikedRecord record = new LikedRecord();
        record.setBizId(formDTO.getBizId());
        record.setBizType(formDTO.getBizType());
        record.setUserId(UserContext.getUser());
        return this.save(record);
    }

    private boolean unLike(LikeRecordFormDTO formDTO) {
        return this.remove(new LambdaQueryWrapper<LikedRecord>()
                .eq(LikedRecord::getBizId, formDTO.getBizId())
                .eq(LikedRecord::getBizType, formDTO.getBizType()));
    }

}
