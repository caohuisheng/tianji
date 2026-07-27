package com.tianji.promotion.service.impl;

import com.tianji.api.dto.promotion.CouponDiscountDTO;
import com.tianji.api.dto.promotion.OrderCouponDTO;
import com.tianji.api.dto.promotion.OrderCourseDTO;
import com.tianji.common.utils.CollUtils;
import com.tianji.common.utils.UserContext;
import com.tianji.promotion.domain.po.Coupon;
import com.tianji.promotion.domain.po.CouponScope;
import com.tianji.promotion.enums.UserCouponStatus;
import com.tianji.promotion.mapper.UserCouponMapper;
import com.tianji.promotion.service.ICouponScopeService;
import com.tianji.promotion.service.IDiscountService;
import com.tianji.promotion.strategy.discount.Discount;
import com.tianji.promotion.strategy.discount.DiscountStrategy;
import com.tianji.promotion.utils.PermuteUtil;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executor;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

/**
 * @author caohuisheng
 * @version 1.0.0
 * @since 2026/7/26
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class DiscountServiceImpl implements IDiscountService {

    private final UserCouponMapper userCouponMapper;
    private final ICouponScopeService scopeService;
    private final Executor discountSolutionExecutor;

    @Override
    public List<CouponDiscountDTO> findDiscountSolution(List<OrderCourseDTO> orderCourses) {
        // 1.查询我的可用优惠券
        List<Coupon> coupons = userCouponMapper.queryMyCoupons(UserContext.getUser());
        // 2.初筛
        // 2.1.计算订单总价
        int totalPrice = orderCourses.stream().mapToInt(OrderCourseDTO::getPrice).sum();
        // 2.2.筛选可用券
        List<Coupon> availableCoupons = coupons.stream()
                .filter(c -> DiscountStrategy.getDiscount(c.getDiscountType()).canUse(totalPrice, c))
                .collect(Collectors.toList());
        // 3.排列组合出所有方案
        // 3.1.细筛（找出每个优惠券的可用课程，并判断是否可用）
        Map<Coupon, List<OrderCourseDTO>> availableCouponMap = findAvailableCoupon(availableCoupons, orderCourses);
        // 3.2.排列组合
        availableCoupons = new ArrayList<>(availableCouponMap.keySet());
        List<List<Coupon>> solutions = PermuteUtil.permute(availableCoupons);
        // 3.3.添加单优惠券的方案
        for (Coupon coupon : availableCoupons) {
            solutions.add(List.of(coupon));
        }
        // 4.计算方案的优惠明细
        List<CouponDiscountDTO> res = Collections.synchronizedList(new ArrayList<>());
        // 4.1.定义闭锁
        CountDownLatch countDownLatch = new CountDownLatch(solutions.size());
        for (List<Coupon> solution : solutions) {
            // 4.2.异步计算
            CompletableFuture.supplyAsync(() -> calculateSolutionDiscount(orderCourses, solution, availableCouponMap))
                            .thenAccept(result -> {
                                res.add(result);
                                countDownLatch.countDown();
                            });
        }
        try {
            countDownLatch.await(1, TimeUnit.SECONDS);
        } catch (InterruptedException e) {
            log.error("计算最优折扣方案被中断，", e);
        }
        // 5.筛选最优解
        return findBestSolution(res);
    }

    @Override
    public CouponDiscountDTO queryDiscountDetailByOrder(OrderCouponDTO orderCouponDTO) {
        // 1.查询优惠券
        List<Coupon> coupons = userCouponMapper.queryCouponByUserCouponIds(orderCouponDTO.getUserCouponIds(), UserCouponStatus.UNUSED);
        if (CollUtils.isEmpty(coupons)) {
            return null;
        }
        // 2.查询每张优惠券的可用课程
        Map<Coupon, List<OrderCourseDTO>> availableCouponMap = findAvailableCoupon(coupons, orderCouponDTO.getCourseList());
        if (availableCouponMap.isEmpty()) {
            return null;
        }
        // 3.计算优惠明细
        return calculateSolutionDiscount(orderCouponDTO.getCourseList(), coupons, availableCouponMap);
    }

    private List<CouponDiscountDTO> findBestSolution(List<CouponDiscountDTO> discounts) {
        // 最优解方案：优惠券相同时保留优惠金额最大的，优惠金额相等时保留优惠券数量最少的
        // 1.准备Map记录最优解
        Map<String, CouponDiscountDTO> moreDiscountMap = new HashMap<>();
        Map<Integer, CouponDiscountDTO> lessCouponMap = new HashMap<>();
        // 2.遍历，筛选最优解
        for (CouponDiscountDTO discount : discounts) {
            // 2.1.计算当前方案的优惠券字符串表示
            String couponIds = discount.getIds().stream().sorted(Long::compare).map(String::valueOf).collect(Collectors.joining(","));
            // 2.2.比较用券相同时，优惠金额是否更大
            CouponDiscountDTO best = moreDiscountMap.get(couponIds);
            if(best != null && discount.getDiscountAmount() <= best.getDiscountAmount()){
                continue;
            }
            moreDiscountMap.put(couponIds, discount);
            // 2.2.比较优惠金额相同时，用券数量是否更少
            best = lessCouponMap.get(discount.getDiscountAmount());
            if(best != null && discount.getIds().size() >= best.getIds().size()){
                continue;
            }
            lessCouponMap.put(discount.getDiscountAmount(), discount);
        }
        // 3.求交集
        Collection<CouponDiscountDTO> bestSolutions = CollUtils.intersection(moreDiscountMap.values(), lessCouponMap.values());
        // 4.按优惠金额排序
        return bestSolutions.stream()
                .sorted(Comparator.comparingInt(CouponDiscountDTO::getDiscountAmount).reversed())
                .collect(Collectors.toList());
    }

    private CouponDiscountDTO calculateSolutionDiscount(List<OrderCourseDTO> courses, List<Coupon> solution,
                                                        Map<Coupon, List<OrderCourseDTO>> couponMap) {
        CouponDiscountDTO res = new CouponDiscountDTO();
        // 1.初始化每个课程的优惠明细
        Map<Long, Integer> discountMap = courses.stream().collect(Collectors.toMap(OrderCourseDTO::getId, c -> 0));
        // 2.遍历每个优惠券，计算折扣
        for (Coupon c : solution) {
            // 2.1.获取可用课程
            List<OrderCourseDTO> availableCourses = couponMap.get(c);
            // 2.2.判断是否可用
            int totalPrice = availableCourses.stream().mapToInt(course -> course.getPrice() - discountMap.get(course.getId())).sum();
            Discount discount = DiscountStrategy.getDiscount(c.getDiscountType());
            if(!discount.canUse(totalPrice, c)){
                // 不可用，跳过
                continue;
            }
            // 2.3.计算优惠金额
            int discountAmount = discount.calculateDiscount(totalPrice, c);
            // 2.4.计算优惠明细
            calculateDiscountDetail(discountMap, totalPrice, discountAmount, availableCourses);
            // 2.5.更新dto
            res.getIds().add(c.getCreater());
            res.getRules().add(discount.getRule(c));
            res.setDiscountAmount(discountAmount + res.getDiscountAmount());
        }
        res.setDiscountDetail(discountMap);
        return res;
    }

    private void calculateDiscountDetail(Map<Long, Integer> discountMap, int totalPrice, int discountAmount, List<OrderCourseDTO> courses) {
        // 剩余折扣金额
        int remailAmount = discountAmount;
        for (int i = 0; i < courses.size(); i++) {
            OrderCourseDTO course = courses.get(i);
            Long courseId = course.getId();
            int amount;
            if(i == courses.size()-1){
                amount = remailAmount;
            }else{
                int realPrice = course.getPrice() - discountMap.get(courseId);
                amount = discountAmount * realPrice / totalPrice;
                remailAmount -= amount;
            }
            discountMap.put(courseId, amount + discountMap.get(courseId));
        }
    }

    private Map<Coupon, List<OrderCourseDTO>> findAvailableCoupon(List<Coupon> coupons, List<OrderCourseDTO> courses){
        Map<Coupon, List<OrderCourseDTO>> res = new HashMap<>(coupons.size());
        for (Coupon coupon : coupons) {
            // 1.找出优惠券的可用课程
            List<OrderCourseDTO> availableCourses = courses;
            if (coupon.getSpecific()) {
                // 限定了范围，找出可用的课程
                List<CouponScope> scopes = scopeService.lambdaQuery().eq(CouponScope::getCouponId, coupon.getId()).list();
                Set<Long> cateIds = scopes.stream().map(CouponScope::getBizId).collect(Collectors.toSet());
                availableCourses = courses.stream().filter(c -> cateIds.contains(c.getCateId())).collect(Collectors.toList());
            }
            if (CollUtils.isEmpty(availableCourses)) {
                continue;
            }
            // 2.计算课程总价
            int totalPrice = availableCourses.stream().mapToInt(OrderCourseDTO::getPrice).sum();
            // 3.判断是否可用
            boolean canUse = DiscountStrategy.getDiscount(coupon.getDiscountType()).canUse(totalPrice, coupon);
            if(canUse) {
                res.put(coupon, availableCourses);
            }
        }
        return res;
    }

}
