package com.tianji.promotion.service;

import com.tianji.common.domain.dto.PageDTO;
import com.tianji.promotion.domain.dto.CouponFormDTO;
import com.tianji.promotion.domain.dto.CouponIssueFormDTO;
import com.tianji.promotion.domain.po.Coupon;
import com.baomidou.mybatisplus.extension.service.IService;
import com.tianji.promotion.domain.query.CouponQuery;
import com.tianji.promotion.domain.vo.CouponDetailVO;
import com.tianji.promotion.domain.vo.CouponPageVO;
import com.tianji.promotion.domain.vo.CouponVO;

import javax.validation.Valid;
import java.util.List;

/**
 * <p>
 * 优惠券的规则信息 服务类
 * </p>
 *
 * @author j1f
 * @since 2026-04-19
 */
public interface ICouponService extends IService<Coupon> {

    void createCoupon(CouponFormDTO couponFormDTO);

    PageDTO<CouponPageVO> pageCoupon(CouponQuery couponQuery);

    void issueCoupon( CouponIssueFormDTO id);

    List<CouponVO> listCoupon();

    void updateCoupon(CouponFormDTO couponFormDTO);

    void removeItById(Long id);

    CouponDetailVO getItById(Long id);

    void pauseCoupon(Long id);
}
