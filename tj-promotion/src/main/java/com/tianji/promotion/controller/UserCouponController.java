package com.tianji.promotion.controller;


import com.tianji.api.dto.promotion.OrderCourseDTO;
import com.tianji.common.utils.UserContext;
import com.tianji.api.dto.promotion.CouponDiscountDTO;
import com.tianji.promotion.service.IDiscountService;
import com.tianji.promotion.service.IUserCouponService;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * <p>
 * 用户领取优惠券的记录，是真正使用的优惠券信息 前端控制器
 * </p>
 *
 * @author j1f
 * @since 2026-04-21
 */
@RestController
@RequiredArgsConstructor
@Api(tags = "用户领取优惠券的记录，是真正使用的优惠券信息")
@RequestMapping("/user-coupons")
public class UserCouponController {
    private final IDiscountService discountService;
    private final IUserCouponService userCouponService;
    @PostMapping("/{couponId}/receive")
    @ApiOperation("领取优惠券")
    public void receiveCoupon(@PathVariable("couponId") Long couponId){
        Long userId = UserContext.getUser();
        userCouponService.receiveCoupon(couponId,userId);
    }
    @PostMapping("/{code}/exchange")
    @ApiOperation("兑换优惠券")
    public void exchangeCoupon(@PathVariable("code") String code){
        userCouponService.exchangeCoupon(code);
    }

    @ApiOperation("查询可用优惠券的方案")
    @PostMapping("/available")
    public List<CouponDiscountDTO> availableCoupon(@RequestBody List<OrderCourseDTO> orderCourseDTOS){
           return discountService.findDiscountSolution(orderCourseDTOS);
    }
}
