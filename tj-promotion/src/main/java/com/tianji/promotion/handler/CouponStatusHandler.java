package com.tianji.promotion.handler;

import com.tianji.common.utils.CollUtils;
import com.tianji.promotion.domain.po.Coupon;
import com.tianji.promotion.enums.CouponStatus;
import com.tianji.promotion.service.ICouponService;
import com.xxl.job.core.handler.annotation.XxlJob;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.Collectors;

/**
 * @author caohuisheng
 * @version 1.0.0
 * @since 2026/7/22
 */
@Component
@RequiredArgsConstructor
public class CouponStatusHandler {

    private final ICouponService couponService;

    private static final int BATCH_SIZE = 500;

    @XxlJob("beginIssueCoupon")
    public void beginIssueCoupon(){
        // 1.查询状态为未开始、发放开始时间小于等于当前时间的优惠券
        List<Coupon> list = couponService.lambdaQuery()
                .eq(Coupon::getStatus, CouponStatus.UN_ISSUE)
                .le(Coupon::getIssueBeginTime, LocalDateTime.now())
                .last("limit " + BATCH_SIZE)
                .list();
        if(CollUtils.isEmpty(list)){
            return;
        }
        // 2.更新状态为进行中
        List<Coupon> updateList = list.stream().map(c ->
                        new Coupon().setId(c.getId()).setStatus(CouponStatus.ISSUING)).collect(Collectors.toList());
        couponService.updateBatchById(updateList);
    }

    @XxlJob("finishIssueCoupon")
    public void finishIssueCoupon(){
        // 1.查询状态为进行中、发放结束时间大于当前时间的优惠券
        List<Coupon> list = couponService.lambdaQuery()
                .eq(Coupon::getStatus, CouponStatus.ISSUING)
                .le(Coupon::getIssueEndTime, LocalDateTime.now())
                .last("limit " + BATCH_SIZE)
                .list();
        if(CollUtils.isEmpty(list)){
            return;
        }
        // 2.更新状态为发放结束
        List<Coupon> updateList = list.stream().map(c ->
                new Coupon().setId(c.getId()).setStatus(CouponStatus.FINISHED)).collect(Collectors.toList());
        couponService.updateBatchById(updateList);
    }

}
