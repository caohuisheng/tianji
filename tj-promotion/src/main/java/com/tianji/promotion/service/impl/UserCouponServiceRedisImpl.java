package com.tianji.promotion.service.impl;

import cn.hutool.core.bean.copier.CopyOptions;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.tianji.common.autoconfigure.mq.RabbitMqHelper;
import com.tianji.common.constants.MqConstants;
import com.tianji.common.domain.dto.PageDTO;
import com.tianji.common.exceptions.BizIllegalException;
import com.tianji.common.utils.BeanUtils;
import com.tianji.common.utils.CollUtils;
import com.tianji.common.utils.NumberUtils;
import com.tianji.common.utils.UserContext;
import com.tianji.promotion.constans.PromotionConstants;
import com.tianji.promotion.constans.RedisConstants;
import com.tianji.promotion.domain.dto.UserCouponDTO;
import com.tianji.promotion.domain.po.Coupon;
import com.tianji.promotion.domain.po.ExchangeCode;
import com.tianji.promotion.domain.po.UserCoupon;
import com.tianji.promotion.domain.query.UserCouponQuery;
import com.tianji.promotion.domain.vo.CouponVO;
import com.tianji.promotion.enums.ExchangeCodeStatus;
import com.tianji.promotion.enums.UserCouponStatus;
import com.tianji.promotion.mapper.CouponMapper;
import com.tianji.promotion.mapper.UserCouponMapper;
import com.tianji.promotion.service.IExchangeCodeService;
import com.tianji.promotion.service.IUserCouponServiceRedis;
import com.tianji.promotion.strategy.discount.DiscountStrategy;
import com.tianji.promotion.utils.CodeUtil;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.ClassPathResource;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.RedisScript;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * <p>
 * 用户领取优惠券的记录，是真正使用的优惠券信息 服务实现类
 * </p>
 *
 * @author caohuisheng
 * @since 2026-07-23
 */
@Service
@RequiredArgsConstructor
public class UserCouponServiceRedisImpl extends ServiceImpl<UserCouponMapper, UserCoupon> implements IUserCouponServiceRedis {

    private final CouponMapper couponMapper;

    private final IExchangeCodeService exchangeCodeService;

    private final StringRedisTemplate redisTemplate;
    private final RabbitMqHelper mqHelper;

    private static final RedisScript<Long> RECEIVE_COUPON_SCRIPT;
    private static final RedisScript<String> EXCHANGE_COUPON_SCRIPT;

    static {
        RECEIVE_COUPON_SCRIPT = RedisScript.of(new ClassPathResource("lua/receive_coupon.lua"), Long.class);
        EXCHANGE_COUPON_SCRIPT = RedisScript.of(new ClassPathResource("lua/exchange_coupon.lua"), String.class);
    }

    @Override
    public void receiveCoupon(Long couponId) {
        // 1.执行lua脚本
        String key1 = RedisConstants.COUPON_CACHE_KEY_PREFIX + couponId;
        String key2 = RedisConstants.USER_COUPON_CACHE_KEY_PREFIX + couponId;
        Long userId = UserContext.getUser();
        Long result = redisTemplate.execute(RECEIVE_COUPON_SCRIPT, List.of(key1, key2), userId.toString());
        int r = NumberUtils.null2Zero(result).intValue();
        // 2.判断是否成功
        if (r != 0) {
            throw new BizIllegalException(PromotionConstants.RECEIVE_COUPON_MESSAGE[r - 1]);
        }
        // 4.发送mq消息
        UserCouponDTO dto = new UserCouponDTO();
        dto.setUserId(userId);
        dto.setCouponId(couponId);
        mqHelper.send(MqConstants.Exchange.PROMOTION_EXCHANGE, MqConstants.Key.COUPON_RECEIVE_KEY, dto);
        /*// 1.查询优惠券
        Coupon coupon = queryCouponByCache(couponId);
        if (coupon == null) {
            throw new BadRequestException("优惠券不存在！");
        }
        // 2.校验是否正在发放
        LocalDateTime now = LocalDateTime.now();
        if(now.isBefore(coupon.getIssueBeginTime()) || now.isAfter(coupon.getIssueEndTime())){
            throw new BizIllegalException("优惠券发放未开始或已结束！");
        }
        // 3.校验库存是否充足
        if(coupon.getTotalNum() <= 0){
            throw new BizIllegalException("优惠券库存不足！");
        }
        // 4.校验每人限领数量
        Long userId = UserContext.getUser();
        String key = RedisConstants.USER_COUPON_CACHE_KEY_PREFIX + couponId;
        Long count = redisTemplate.opsForHash().increment(key, userId.toString(), 1);
        if(count > coupon.getUserLimit()){
            throw new BizIllegalException("超出每人限领数量！");
        }
        // 5.扣减库存
        redisTemplate.opsForHash().increment(RedisConstants.COUPON_CACHE_KEY_PREFIX + couponId, "totalNum", -1);
        // 4.发送mq消息
        UserCouponDTO dto = new UserCouponDTO();
        dto.setUserId(userId);
        dto.setCouponId(couponId);
        mqHelper.send(MqConstants.Exchange.PROMOTION_EXCHANGE, MqConstants.Key.COUPON_RECEIVE_KEY, dto);*/
    }

    private Coupon queryCouponByCache(Long couponId) {
        String key = RedisConstants.COUPON_CACHE_KEY_PREFIX + couponId;
        Map<Object, Object> map = redisTemplate.opsForHash().entries(key);
        if (map.isEmpty()) {
            return null;
        }
        return BeanUtils.mapToBean(map, Coupon.class, false, CopyOptions.create());
    }

    @Override
    public void exchangeCoupon(String code) {
        // 1.校验并解析验证码
        long serialNum = CodeUtil.parseCode(code);
        // 2.执行lua脚本
        String key1 = RedisConstants.COUPON_CODE_MAP_KEY;
        String key2 = RedisConstants.COUPON_CODE_RAGNE_KEY;
        Long userId = UserContext.getUser();
        String result = redisTemplate.execute(EXCHANGE_COUPON_SCRIPT, List.of(key1, key2),
                String.valueOf(serialNum), String.valueOf(serialNum + 5000), userId.toString());
        long r = NumberUtils.parseLong(result);
        // 3.判断执行结果
        if (r <= 5) {
            throw new BizIllegalException(PromotionConstants.EXCHANGE_COUPON_MESSAGE[(int) r - 1]);
        }
        // 4.发送mq消息
        UserCouponDTO dto = new UserCouponDTO();
        dto.setUserId(userId);
        dto.setCouponId(r);
        dto.setSerialNum(serialNum);
        mqHelper.send(MqConstants.Exchange.PROMOTION_EXCHANGE, MqConstants.Key.COUPON_RECEIVE_KEY, dto);
        /*// 1.校验并解析验证码
        long serialNum = CodeUtil.parseCode(code);
        // 2.校验是否已经兑换
        boolean exchanged = exchangeCodeService.updateExchangeMark(serialNum, true);
        if (exchanged) {
            throw new BizIllegalException("兑换码已经被兑换了！");
        }
        try {
            // 3.查询优惠券
            Long couponId = exchangeCodeService.getExchangeTargetId(serialNum);
            if (couponId == null) {
                throw new BadRequestException("无效兑换码！");
            }
            Coupon coupon = queryCouponByCache(couponId);
            if (coupon == null) {
                throw new BadRequestException("优惠券不存在！");
            }
            // 4.校验是否正在发放
            LocalDateTime now = LocalDateTime.now();
            if(now.isBefore(coupon.getIssueBeginTime()) || now.isAfter(coupon.getIssueEndTime())){
                throw new BizIllegalException("优惠券发放未开始或已结束！");
            }
            // 5.校验每人限领数量
            Long userId = UserContext.getUser();
            String key = RedisConstants.USER_COUPON_CACHE_KEY_PREFIX + couponId;
            Long count = redisTemplate.opsForHash().increment(key, userId.toString(), 1);
            if(count > coupon.getUserLimit()){
                throw new BizIllegalException("超出每人限领数量！");
            }
            // 6.发送mq消息
            UserCouponDTO dto = new UserCouponDTO();
            dto.setUserId(userId);
            dto.setCouponId(couponId);
            dto.setSerialNum(serialNum);
            mqHelper.send(MqConstants.Exchange.PROMOTION_EXCHANGE, MqConstants.Key.COUPON_RECEIVE_KEY, dto);
        } catch (Exception e) {
            // 重置兑换标记为0
            exchangeCodeService.updateExchangeMark(serialNum, false);
            throw e;
        }*/
    }

    @Transactional
    @Override
    public void checkAndSaveUserCoupon(UserCouponDTO dto) {
        // 1.查询优惠券
        Long couponId = dto.getCouponId();
        Long userId = dto.getUserId();
        Coupon coupon = couponMapper.selectById(couponId);
        if (coupon == null) {
            throw new BizIllegalException("优惠券不存在！");
        }
        // 2.更新优惠券已发放数量 +1
        int res = couponMapper.incrIssueNum(couponId);
        if (res == 0) {
            throw new BizIllegalException("优惠券库存不足！");
        }
        // 3.生成用户券
        saveUserCoupon(coupon, userId);
        // 4.更新兑换码状态
        if (dto.getSerialNum() != null) {
            exchangeCodeService.lambdaUpdate()
                    .set(ExchangeCode::getStatus, ExchangeCodeStatus.USED)
                    .eq(ExchangeCode::getId, dto.getSerialNum())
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

    @Override
    @Transactional
    public void writeOffCoupon(List<Long> userCouponIds) {
        // 1.查询用户券
        List<UserCoupon> userCoupons = listByIds(userCouponIds);
        // 2.过滤过期的券
        List<UserCoupon> list = userCoupons.stream()
                .filter(uc -> {
                    if (uc == null) {
                        return false;
                    }
                    if (uc.getStatus() != UserCouponStatus.UNUSED) {
                        return false;
                    }
                    LocalDateTime now = LocalDateTime.now();
                    return !now.isBefore(uc.getTermBeginTime()) && !now.isAfter(uc.getTermEndTime());
                })
                .map(uc -> new UserCoupon().setId(uc.getId()).setStatus(UserCouponStatus.USED))
                .collect(Collectors.toList());
        // 3.核销，修改用户券的状态
        this.updateBatchById(list);
        // 4.修改优惠券的已使用数量
        List<Long> couponIds = userCoupons.stream()
                .map(UserCoupon::getCouponId)
                .collect(Collectors.toList());
        int r = couponMapper.incrUsedNum(couponIds, 1);
        if(r <= 0){
            throw new BizIllegalException("更新优惠券使用数量失败！");
        }
    }

    @Override
    @Transactional
    public void refundCoupon(List<Long> userCouponIds) {
        // 1.查询用户券
        List<UserCoupon> userCoupons = listByIds(userCouponIds);
        // 2.过滤无效券
        List<UserCoupon> list = userCoupons.stream()
                .filter(uc -> uc != null && uc.getStatus() == UserCouponStatus.USED)
                .map(uc -> {
                    UserCoupon userCoupon = new UserCoupon();
                    userCoupon.setId(uc.getId());
                    UserCouponStatus status = LocalDateTime.now().isAfter(uc.getTermEndTime()) ? UserCouponStatus.EXPIRED : UserCouponStatus.UNUSED;
                    userCoupon.setStatus(status);
                    return userCoupon;
                })
                .collect(Collectors.toList());
        // 3.更新用户券状态
        this.updateBatchById(list);
        // 4.修改优惠券的已使用数量
        List<Long> couponIds = userCoupons.stream().map(UserCoupon::getCouponId).collect(Collectors.toList());
        int r = couponMapper.incrUsedNum(couponIds, -1);
        if(r <= 0){
            throw new BizIllegalException("更新优惠券使用数量失败！");
        }
    }

    @Override
    public List<String> queryDiscountRules(List<Long> userCouponIds) {
        // 1.查询优惠券
        List<Coupon> coupons = getBaseMapper().queryCouponByUserCouponIds(userCouponIds, UserCouponStatus.USED);
        // 2.封装结果
        return coupons.stream()
                .map(c -> DiscountStrategy.getDiscount(c.getDiscountType()).getRule(c))
                .collect(Collectors.toList());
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
