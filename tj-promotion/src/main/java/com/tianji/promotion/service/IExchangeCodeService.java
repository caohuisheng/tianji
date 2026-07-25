package com.tianji.promotion.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.tianji.common.domain.dto.PageDTO;
import com.tianji.promotion.domain.po.Coupon;
import com.tianji.promotion.domain.po.ExchangeCode;
import com.tianji.promotion.domain.query.CodeQuery;
import com.tianji.promotion.domain.vo.ExchangeCodePageVO;

/**
 * <p>
 * 兑换码 服务类
 * </p>
 *
 * @author caohuisheng
 * @since 2026-07-22
 */
public interface IExchangeCodeService extends IService<ExchangeCode> {

    void asyncGenerateCode(Coupon coupon);

    PageDTO<ExchangeCodePageVO> queryExchangeCodeByPage(CodeQuery query);

    boolean updateExchangeMark(long serialNum, boolean flag);

    Long getExchangeTargetId(long serialNum);

}
