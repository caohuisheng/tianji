package com.tianji.remark.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.tianji.remark.domain.dto.LikeRecordFormDTO;
import com.tianji.remark.domain.po.LikedRecord;

import java.util.List;
import java.util.Set;

/**
 * <p>
 * 点赞记录表 服务类
 * </p>
 *
 * @author caohuisheng
 * @since 2026-07-16
 */
public interface ILikedRecordRedisService extends IService<LikedRecord> {

    void saveLikedRecord(LikeRecordFormDTO formDTO);

    Set<Long> isBizLiked(List<Long> bizIds);

    void checkLikedTimes(String bizType, Integer bizBatchSize);

}
