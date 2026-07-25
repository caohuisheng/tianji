package com.tianji.promotion.service.impl;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.tianji.common.autoconfigure.mq.RabbitMqHelper;
import com.tianji.common.autoconfigure.redisson.annotations.Lock;
import com.tianji.common.domain.dto.PageDTO;
import com.tianji.common.exceptions.BadRequestException;
import com.tianji.common.exceptions.BizIllegalException;
import com.tianji.common.utils.BeanUtils;
import com.tianji.common.utils.CollUtils;
import com.tianji.common.utils.UserContext;
import com.tianji.promotion.domain.po.Coupon;
import com.tianji.promotion.domain.po.ExchangeCode;
import com.tianji.promotion.domain.po.UserCoupon;
import com.tianji.promotion.domain.query.UserCouponQuery;
import com.tianji.promotion.domain.vo.CouponVO;
import com.tianji.promotion.enums.ExchangeCodeStatus;
import com.tianji.promotion.mapper.CouponMapper;
import com.tianji.promotion.mapper.UserCouponMapper;
import com.tianji.promotion.service.IExchangeCodeService;
import com.tianji.promotion.service.IUserCouponService;
import com.tianji.promotion.utils.CodeUtil;
import lombok.RequiredArgsConstructor;
import org.springframework.aop.framework.AopContext;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.Collectors;

/**
 * <p>
 * 用户领取优惠券的记录，是真正使用的优惠券信息 服务实现类
 * </p>
 *
 * @author caohuisheng
 * @since 2026-07-23
 */
// @Service
@RequiredArgsConstructor
public class UserCouponServiceImpl extends ServiceImpl<UserCouponMapper, UserCoupon> implements IUserCouponService {

    private final CouponMapper couponMapper;

    private final IExchangeCodeService exchangeCodeService;

    private final StringRedisTemplate redisTemplate;
    private final RabbitMqHelper mqHelper;

    /*@Override
    // @Transactional
    public void receiveCoupon(Long couponId) {
        // 1.查询优惠券
        Coupon coupon = couponMapper.selectById(couponId);
        if (coupon == null) {
            throw new BadRequestException("优惠券不存在！");
        }
        // 2.校验是否正在发放
        LocalDateTime now = LocalDateTime.now();
        if(now.isBefore(coupon.getIssueBeginTime()) || now.isAfter(coupon.getIssueEndTime())){
            throw new BizIllegalException("优惠券发放未开始或已结束！");
        }
        // 3.校验库存是否充足
        if(coupon.getIssueNum() >= coupon.getTotalNum()){
            throw new BizIllegalException("优惠券库存不足！");
        }
        // 4.校验并保存用户券
        Long userId = UserContext.getUser();
        synchronized (userId.toString().intern()){
            IUserCouponService userCouponService = (IUserCouponService) AopContext.currentProxy();
            userCouponService.checkAndSaveUserCoupon(coupon, userId, null);
        }
    }*/

    @Override
    // @Transactional
    public void receiveCoupon(Long couponId) {
        // 1.查询优惠券
        Coupon coupon = couponMapper.selectById(couponId);
        if (coupon == null) {
            throw new BadRequestException("优惠券不存在！");
        }
        // 2.校验是否正在发放
        LocalDateTime now = LocalDateTime.now();
        if(now.isBefore(coupon.getIssueBeginTime()) || now.isAfter(coupon.getIssueEndTime())){
            throw new BizIllegalException("优惠券发放未开始或已结束！");
        }
        // 3.校验库存是否充足
        if(coupon.getIssueNum() >= coupon.getTotalNum()){
            throw new BizIllegalException("优惠券库存不足！");
        }
        // 4.校验并保存用户券
        Long userId = UserContext.getUser();
        String key = "lock:coupon:" + userId;
        IUserCouponService userCouponService = (IUserCouponService) AopContext.currentProxy();
        userCouponService.checkAndSaveUserCoupon(coupon, userId, null);
    }

    /*@Override
    // @Transactional
    public void exchangeCoupon(String code) {
        // 1.校验并解析验证码
        long serialNum = CodeUtil.parseCode(code);
        // 2.校验是否已经兑换
        boolean exchanged = exchangeCodeService.updateExchangeMark(serialNum, true);
        if (exchanged) {
            throw new BizIllegalException("兑换码已经被兑换了！");
        }
        try {
            // 3.查询兑换码
            ExchangeCode exchangeCode = exchangeCodeService.getById(serialNum);
            if (exchangeCode == null) {
                throw new BizIllegalException("兑换码不存在！");
            }
            // 4.校验是否过期
            if (exchangeCode.getExpiredTime().isBefore(LocalDateTime.now())) {
                throw new BizIllegalException("兑换码已过期！");
            }
            // 5.校验并保存用户券
            Coupon coupon = couponMapper.selectById(exchangeCode.getExchangeTargetId());
            if (coupon == null) {
                throw new BizIllegalException("优惠券不存在！");
            }
            Long userId = UserContext.getUser();
            synchronized (userId.toString().intern()){
                IUserCouponService userCouponService = (IUserCouponService) AopContext.currentProxy();
                userCouponService.checkAndSaveUserCoupon(coupon, userId, serialNum);
            }
            // throw new RuntimeException();
        } catch (Exception e) {
            // 重置兑换标记为0
            exchangeCodeService.updateExchangeMark(serialNum, false);
            throw e;
        }
    }*/

    @Override
    public void exchangeCoupon(String code) {
        // 1.校验并解析验证码
        long serialNum = CodeUtil.parseCode(code);
        // 2.校验是否已经兑换
        boolean exchanged = exchangeCodeService.updateExchangeMark(serialNum, true);
        if (exchanged) {
            throw new BizIllegalException("兑换码已经被兑换了！");
        }
        try {
            // 3.查询兑换码
            ExchangeCode exchangeCode = exchangeCodeService.getById(serialNum);
            if (exchangeCode == null) {
                throw new BizIllegalException("兑换码不存在！");
            }
            // 4.校验是否过期
            if (exchangeCode.getExpiredTime().isBefore(LocalDateTime.now())) {
                throw new BizIllegalException("兑换码已过期！");
            }
            // 5.校验并保存用户券
            Coupon coupon = couponMapper.selectById(exchangeCode.getExchangeTargetId());
            if (coupon == null) {
                throw new BadRequestException("优惠券不存在！");
            }
            // 4.校验是否正在发放
            LocalDateTime now = LocalDateTime.now();
            if(now.isBefore(coupon.getIssueBeginTime()) || now.isAfter(coupon.getIssueEndTime())){
                throw new BizIllegalException("优惠券发放未开始或已结束！");
            }
            // 5.校验并保存用户券
            Long userId = UserContext.getUser();
            IUserCouponService userCouponService = (IUserCouponService) AopContext.currentProxy();
            userCouponService.checkAndSaveUserCoupon(coupon, userId, serialNum);
        } catch (Exception e) {
            // 重置兑换标记为0
            exchangeCodeService.updateExchangeMark(serialNum, false);
            throw e;
        }
    }

    @Lock(name = "lock:coupon:#{T(com.tianji.common.utils.UserContext).getUser()}")
    @Transactional
    @Override
    public void checkAndSaveUserCoupon(Coupon coupon, Long userId, Long serialNum) {
        Long couponId = coupon.getId();
        // 4.校验是否超出限领数量
        Integer issuedCount = lambdaQuery()
                .eq(UserCoupon::getCouponId, couponId)
                .eq(UserCoupon::getUserId, userId)
                .count();
        if (issuedCount >= coupon.getUserLimit()) {
            throw new BizIllegalException("用户已领取数量超出限领数量！");
        }
        // 5.更新优惠券已发放数量 +1
        int res = couponMapper.incrIssueNum(couponId);
        if (res == 0) {
            throw new BizIllegalException("优惠券库存不足！");
        }
        // 6.生成用户券
        saveUserCoupon(coupon, userId);
        // 8.更新兑换码状态
        if (serialNum != null) {
            exchangeCodeService.lambdaUpdate()
                    .set(ExchangeCode::getStatus, ExchangeCodeStatus.USED)
                    .eq(ExchangeCode::getId, serialNum)
                    .update();
        }
    }

    @Override
    public PageDTO<CouponVO> queryUserCouponByPage(UserCouponQuery query) {
        // 1.分页查询用户券
        Page<UserCoupon> page = lambdaQuery()
                .eq(UserCoupon::getStatus, query.getStatus())
                .page(query.toMpPageDefaultSortByCreateTimeDesc());
        List<UserCoupon> records = page.getRecords();
        if (CollUtils.isEmpty(records)) {
            return PageDTO.empty(page);
        }
        // 2.查询对应的优惠券
        List<Long> couponIds = records.stream().map(UserCoupon::getCouponId).collect(Collectors.toList());
        List<Coupon> coupons = couponMapper.selectBatchIds(couponIds);
        // 3.封装数据返回
        List<CouponVO> voList = BeanUtils.copyList(coupons, CouponVO.class);
        return PageDTO.of(page, voList);
    }

    private void saveUserCoupon(Coupon coupon, Long userId) {
        UserCoupon userCoupon = new UserCoupon();
        userCoupon.setUserId(userId);
        userCoupon.setCouponId(coupon.getId());
        LocalDateTime termBeginTime = coupon.getTermBeginTime();
        LocalDateTime termEndTime = coupon.getTermEndTime();
        if (termBeginTime == null) {
            termBeginTime = LocalDateTime.now();
            termEndTime = termBeginTime.plusDays(coupon.getTermDays());
        }
        userCoupon.setTermBeginTime(termBeginTime);
        userCoupon.setTermEndTime(termEndTime);
        save(userCoupon);
    }

}
