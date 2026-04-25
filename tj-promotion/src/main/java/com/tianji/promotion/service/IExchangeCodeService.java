package com.tianji.promotion.service;

import com.tianji.promotion.domain.po.Coupon;
import com.tianji.promotion.domain.po.ExchangeCode;
import com.baomidou.mybatisplus.extension.service.IService;

/**
 * <p>
 * 兑换码 服务类
 * </p>
 *
 * @author j1f
 * @since 2026-04-19
 */
public interface IExchangeCodeService extends IService<ExchangeCode> {

    void asyncGenerate(Coupon byId);

    boolean checkCode(long l,boolean statue);
}
