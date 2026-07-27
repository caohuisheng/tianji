package com.tianji.promotion.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.tianji.api.cache.CategoryCache;
import com.tianji.api.dto.course.CategoryBasicDTO;
import com.tianji.common.domain.dto.PageDTO;
import com.tianji.common.exceptions.BadRequestException;
import com.tianji.common.exceptions.BizIllegalException;
import com.tianji.common.utils.BeanUtils;
import com.tianji.common.utils.CollUtils;
import com.tianji.common.utils.DateUtils;
import com.tianji.common.utils.StringUtils;
import com.tianji.promotion.constans.RedisConstants;
import com.tianji.promotion.domain.dto.CouponFormDTO;
import com.tianji.promotion.domain.dto.CouponIssueFormDTO;
import com.tianji.promotion.domain.po.Coupon;
import com.tianji.promotion.domain.po.CouponScope;
import com.tianji.promotion.domain.po.UserCoupon;
import com.tianji.promotion.domain.query.CouponQuery;
import com.tianji.promotion.domain.vo.CouponDetailVO;
import com.tianji.promotion.domain.vo.CouponPageVO;
import com.tianji.promotion.domain.vo.CouponScopeVO;
import com.tianji.promotion.domain.vo.CouponVO;
import com.tianji.promotion.enums.CouponStatus;
import com.tianji.promotion.enums.ObtainType;
import com.tianji.promotion.enums.UserCouponStatus;
import com.tianji.promotion.mapper.CouponMapper;
import com.tianji.promotion.service.ICouponScopeService;
import com.tianji.promotion.service.ICouponService;
import com.tianji.promotion.service.IExchangeCodeService;
import com.tianji.promotion.service.IUserCouponServiceRedis;
import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * <p>
 * 优惠券的规则信息 服务实现类
 * </p>
 *
 * @author caohuisheng
 * @since 2026-07-22
 */
@Service
@RequiredArgsConstructor
public class CouponServiceImpl extends ServiceImpl<CouponMapper, Coupon> implements ICouponService {

    private final ICouponScopeService couponScopeService;
    private final IExchangeCodeService exchangeCodeService;
    private final CategoryCache categoryCache;
    private final IUserCouponServiceRedis userCouponService;
    private final StringRedisTemplate redisTemplate;

    @Override
    @Transactional
    public void saveCoupon(CouponFormDTO dto) {
        // 1.保存优惠券
        Coupon coupon = BeanUtils.copyBean(dto, Coupon.class);
        this.save(coupon);
        if (!coupon.getSpecific()) {
            // 没有范围限定，直接返回
            return;
        }
        // 2.保存优惠券作用范围
        if (CollUtils.isEmpty(dto.getScopes())) {
            throw new BadRequestException("作用范围不能为空！");
        }
        List<CouponScope> list = dto.getScopes().stream().map(bizId ->
                        new CouponScope().setCouponId(coupon.getId()).setBizId(bizId).setType(1)).collect(Collectors.toList());
        couponScopeService.saveBatch(list);
    }

    @Override
    public PageDTO<CouponPageVO> queryCouponByPage(CouponQuery query) {
        // 1.分页查询
        Integer type = query.getType();
        Integer status = query.getStatus();
        String name = query.getName();
        Page<Coupon> page = lambdaQuery()
                .eq(type != null, Coupon::getDiscountType, type)
                .eq(status != null, Coupon::getStatus, status)
                .like(StringUtils.isNotBlank(name), Coupon::getName, name)
                .page(query.toMpPageDefaultSortByCreateTimeDesc());
        List<Coupon> records = page.getRecords();
        // 2.封装返回
        List<CouponPageVO> voList = BeanUtils.copyList(records, CouponPageVO.class);
        return PageDTO.of(page, voList);
    }

    @Override
    public void beginIssue(CouponIssueFormDTO dto) {
        // 1.查询优惠券
        Coupon coupon = getById(dto.getId());
        if (coupon == null) {
            throw new BadRequestException("优惠券不存在！");
        }
        // 2.判断当前状态是否为待发放或暂停
        if (coupon.getStatus() != CouponStatus.DRAFT && coupon.getStatus() != CouponStatus.PAUSE) {
            throw new BizIllegalException("优惠券状态错误！");
        }
        // 3.判断是否为立即发放
        LocalDateTime now = LocalDateTime.now();
        boolean isBegin = dto.getIssueBeginTime() == null || !dto.getIssueBeginTime().isAfter(now);
        // 4.更新优惠券
        Coupon couponUpdate = BeanUtils.copyBean(dto, Coupon.class);
        if (isBegin) {
            couponUpdate.setStatus(CouponStatus.ISSUING);
            couponUpdate.setIssueBeginTime(now);
        } else {
            couponUpdate.setStatus(CouponStatus.UN_ISSUE);
        }
        this.updateById(couponUpdate);
        // 4.生成兑换码
        // 判断优惠券获取方式是否为兑换码 状态是否为待发放
        if (coupon.getObtainWay() == ObtainType.ISSUE && coupon.getStatus() == CouponStatus.DRAFT) {
            coupon.setIssueEndTime(couponUpdate.getIssueEndTime());
            exchangeCodeService.asyncGenerateCode(coupon);
        }
        // 5.缓存优惠券数据
        if(isBegin){
            coupon.setIssueBeginTime(couponUpdate.getIssueBeginTime());
            coupon.setIssueEndTime(couponUpdate.getIssueEndTime());
            cacheCouponInfo(coupon);
        }
    }

    private void cacheCouponInfo(Coupon coupon) {
        Map<String, String> map = new HashMap<>();
        map.put("totalNum", String.valueOf(coupon.getTotalNum()));
        map.put("userLimit", String.valueOf(coupon.getUserLimit()));
        map.put("issueBeginTime", String.valueOf(DateUtils.toEpochMilli(coupon.getIssueBeginTime())));
        map.put("issueEndTime", String.valueOf(DateUtils.toEpochMilli(coupon.getIssueEndTime())));
        String key = RedisConstants.COUPON_CACHE_KEY_PREFIX + coupon.getId();
        redisTemplate.opsForHash().putAll(key, map);
    }

    @Override
    @Transactional
    public void deleteCoupon(Long id) {
        // 1.查询优惠券
        Coupon coupon = getById(id);
        if (coupon == null) {
            throw new BadRequestException("优惠券不存在！");
        }
        // 2.判断状态是否为待发放
        if (coupon.getStatus() != CouponStatus.DRAFT){
            throw new BizIllegalException("优惠券状态错误！");
        }
        // 3.删除优惠券
        removeById(id);
        // 4.删除对应的作用范围数据
        couponScopeService.remove(new LambdaQueryWrapper<CouponScope>()
                .eq(CouponScope::getCouponId, id));
    }

    @Override
    public CouponDetailVO queryCouponById(Long id) {
        // 1.根据id查询优惠券
        Coupon coupon = getById(id);
        if (coupon == null) {
            throw new BadRequestException("优惠券不存在！");
        }
        // 2.查询对应的使用范围信息
        List<CouponScope> scopeList = couponScopeService.lambdaQuery()
                .eq(CouponScope::getCouponId, id)
                .list();
        List<Long> categoryIds = scopeList.stream().map(CouponScope::getBizId).collect(Collectors.toList());
        List<CategoryBasicDTO> dtos = categoryCache.queryCategoryByIds(categoryIds);
        List<CouponScopeVO> scopes = BeanUtils.copyList(dtos, CouponScopeVO.class);
        // 3.封装数据
        CouponDetailVO res = BeanUtils.copyBean(coupon, CouponDetailVO.class);
        res.setScopes(scopes);
        return res;
    }

    @Override
    @Transactional
    public void updateCouponById(CouponFormDTO dto) {
        // 1.根据id查询优惠券
        Coupon coupon = getById(dto.getId());
        if (coupon == null) {
            throw new BadRequestException("优惠券不存在！");
        }
        // 2.判断状态是否为待发放
        if (coupon.getStatus() != CouponStatus.DRAFT){
            throw new BizIllegalException("优惠券状态错误！");
        }
        // 3.修改优惠券
        Coupon c = BeanUtils.copyBean(dto, Coupon.class);
        updateById(c);
        // 4.修改对应的作用范围
        // 删除原来的作用范围
        couponScopeService.remove(new LambdaQueryWrapper<CouponScope>().eq(CouponScope::getCouponId, dto.getId()));
        // 保存修改后的作用范围
        List<CouponScope> list = dto.getScopes().stream().map(bizId ->
                new CouponScope().setCouponId(coupon.getId()).setBizId(bizId).setType(1)).collect(Collectors.toList());
        couponScopeService.saveBatch(list);
    }

    @Override
    public void pauseIssueCoupon(Long id) {
        // 1.查询优惠券
        Coupon coupon = getById(id);
        if (coupon == null) {
            throw new BadRequestException("优惠券不存在！");
        }
        // 2.判断优惠券状态是否为发放中
        if (coupon.getStatus() != CouponStatus.ISSUING){
            throw new BizIllegalException("优惠券状态错误！");
        }
        // 3.更新优惠券状态为暂停
        Coupon c = new Coupon();
        c.setId(id).setStatus(CouponStatus.PAUSE);
        updateById(c);
        // 4.删除优惠券缓存
        redisTemplate.delete(RedisConstants.COUPON_CACHE_KEY_PREFIX + id);
    }

    @Override
    public List<CouponVO> queryIssuingCoupon() {
        // 1.查询发放中、手动领取的优惠券列表
        List<Coupon> coupons = lambdaQuery()
                .eq(Coupon::getStatus, CouponStatus.ISSUING)
                .eq(Coupon::getObtainWay, ObtainType.PUBLIC)
                .list();
        if (CollUtils.isEmpty(coupons)) {
            return CollUtils.emptyList();
        }
        // 2.查询用户已经领取的优惠券信息
        List<Long> couponIds = coupons.stream().map(Coupon::getId).collect(Collectors.toList());
        // 2.1.查询用户已经领取的优惠券列表
        List<UserCoupon> userCoupons = userCouponService.lambdaQuery()
                .in(UserCoupon::getCouponId, couponIds)
                .list();
        // 2.2.统计用户已经领取的优惠券数量
        Map<Long, Long> issuedMap = userCoupons.stream().collect(Collectors.groupingBy(UserCoupon::getCouponId, Collectors.counting()));
        // 2.3.统计用户已经领取且未使用的优惠券数量
        Map<Long, Long> unusedMap = userCoupons.stream().filter(e -> e.getStatus() == UserCouponStatus.UNUSED)
                .collect(Collectors.groupingBy(UserCoupon::getCouponId, Collectors.counting()));
        // 3.封装数据返回
        List<CouponVO> res = new ArrayList<>(coupons.size());
        for (Coupon coupon : coupons) {
            CouponVO vo = BeanUtils.copyBean(coupon, CouponVO.class);
            res.add(vo);
            // 是否可以领取：已发行数量<总数量 && 用户已领取数量<用户限领数量
            vo.setAvailable(coupon.getIssueNum() < coupon.getTotalNum() && issuedMap.getOrDefault(coupon.getId(), 0L) < coupon.getUserLimit());
            // 是否可以使用：用户未使用的数量>0
            vo.setReceived(unusedMap.getOrDefault(coupon.getId(), 0L) > 0);
        }
        return res;
    }

}
