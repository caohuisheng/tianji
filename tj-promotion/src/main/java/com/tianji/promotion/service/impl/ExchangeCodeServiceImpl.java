package com.tianji.promotion.service.impl;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.tianji.common.domain.dto.PageDTO;
import com.tianji.common.utils.BeanUtils;
import com.tianji.common.utils.CollUtils;
import com.tianji.promotion.constans.RedisConstants;
import com.tianji.promotion.domain.po.Coupon;
import com.tianji.promotion.domain.po.ExchangeCode;
import com.tianji.promotion.domain.query.CodeQuery;
import com.tianji.promotion.domain.vo.ExchangeCodePageVO;
import com.tianji.promotion.mapper.ExchangeCodeMapper;
import com.tianji.promotion.service.IExchangeCodeService;
import com.tianji.promotion.utils.CodeUtil;
import org.springframework.data.redis.core.BoundValueOperations;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * <p>
 * 兑换码 服务实现类
 * </p>
 *
 * @author caohuisheng
 * @since 2026-07-22
 */
@Service
public class ExchangeCodeServiceImpl extends ServiceImpl<ExchangeCodeMapper, ExchangeCode> implements IExchangeCodeService {

    private final StringRedisTemplate redisTemplate;
    private final BoundValueOperations<String, String> ops;

    public ExchangeCodeServiceImpl(StringRedisTemplate redisTemplate) {
        this.redisTemplate = redisTemplate;
        this.ops = redisTemplate.boundValueOps(RedisConstants.COUPON_CODE_SERIAL_KEY);
    }

    @Override
    @Async("generateExchangeCodeExecutor")
    public void asyncGenerateCode(Coupon coupon) {
        // 1.获取最大序列号
        Integer totalNum = coupon.getTotalNum();
        Long result = ops.increment(totalNum);
        if (result == null) {
            return;
        }
        int maxSerialNum = result.intValue();
        // 2.生成兑换码
        Long couponId = coupon.getId();
        List<ExchangeCode> list = new ArrayList<>();
        for (int i = maxSerialNum - totalNum + 1; i <= maxSerialNum; i++) {
            String code = CodeUtil.generateCode(i, couponId);
            ExchangeCode e = new ExchangeCode();
            e.setCode(code);
            e.setId(i);
            e.setExchangeTargetId(couponId);
            e.setExpiredTime(coupon.getIssueEndTime());
            list.add(e);
        }
        // 3.保存到数据库
        this.saveBatch(list);
        // 4.将兑换码的最大序列号写入redis
        redisTemplate.opsForZSet().add(RedisConstants.COUPON_CODE_RAGNE_KEY, couponId.toString(), maxSerialNum);
    }

    @Override
    public PageDTO<ExchangeCodePageVO> queryExchangeCodeByPage(CodeQuery query) {
        // 1.分页查询
        Page<ExchangeCode> page = lambdaQuery()
                .eq(ExchangeCode::getExchangeTargetId, query.getCouponId())
                .eq(ExchangeCode::getStatus, query.getStatus())
                .page(query.toMpPageDefaultSortByCreateTimeDesc());
        List<ExchangeCode> records = page.getRecords();
        // 2.封装数据
        List<ExchangeCodePageVO> voList = BeanUtils.copyList(records, ExchangeCodePageVO.class);
        return PageDTO.of(page, voList);
    }

    @Override
    public boolean updateExchangeMark(long serialNum, boolean flag) {
        Boolean res = redisTemplate.opsForValue().setBit(RedisConstants.COUPON_CODE_MAP_KEY, serialNum - 1, flag);
        return res != null && res;
    }

    @Override
    public Long getExchangeTargetId(long serialNum) {
        // 获取比当前序列号大的第一个优惠券id
        String key = RedisConstants.COUPON_CODE_RAGNE_KEY;
        Set<String> results = redisTemplate.opsForZSet().rangeByScore(key, serialNum, serialNum + 5000, 0, 1);
        return CollUtils.isEmpty(results) ? null : Long.valueOf(results.iterator().next());
    }

}
