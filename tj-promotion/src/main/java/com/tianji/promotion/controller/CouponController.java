package com.tianji.promotion.controller;


import com.tianji.common.domain.dto.PageDTO;
import com.tianji.promotion.domain.dto.CouponFormDTO;
import com.tianji.promotion.domain.dto.CouponIssueFormDTO;
import com.tianji.promotion.domain.query.CouponQuery;
import com.tianji.promotion.domain.vo.CouponDetailVO;
import com.tianji.promotion.domain.vo.CouponPageVO;
import com.tianji.promotion.domain.vo.CouponVO;
import com.tianji.promotion.service.ICouponService;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import javax.validation.Valid;
import java.util.List;

/**
 * <p>
 * 优惠券的规则信息 前端控制器
 * </p>
 *
 * @author j1f
 * @since 2026-04-19
 */
@RestController
@RequestMapping("/coupons")
@RequiredArgsConstructor
@Api(tags = "优惠券相关接口")
public class CouponController{
    private final ICouponService couponService;
    @PostMapping
    @ApiOperation("创建优惠券")
    public void createCoupon(@RequestBody @Valid CouponFormDTO couponFormDTO){
          couponService.createCoupon(couponFormDTO);
    }
    @GetMapping("/page")
    @ApiOperation("分页查询优惠券")
    public PageDTO<CouponPageVO> pageCoupon(CouponQuery couponQuery){
        return couponService.pageCoupon(couponQuery);
    }
    @PutMapping("/{id}/issue")
    @ApiOperation("发放优惠券")
    public void issueCoupon(@RequestBody @Valid CouponIssueFormDTO dto){
          couponService.issueCoupon(dto);
    }
    @GetMapping("/list")
    @ApiOperation("查询优惠券列表")
    public List<CouponVO> listCoupon(){
        return couponService.listCoupon();
    }
    @PutMapping("/{id}")
    @ApiOperation("更新优惠券")
    public void updateCoupon(@RequestBody @Valid CouponFormDTO couponFormDTO){
          couponService.updateCoupon(couponFormDTO);
    }
    @DeleteMapping("/{id}")
    @ApiOperation("删除优惠券")
    public void deleteCoupon(@PathVariable Long id){
          couponService.removeItById(id);
    }
    @GetMapping("/{id}")
    @ApiOperation("查询优惠券")
    public CouponDetailVO getCoupon(@PathVariable Long id){
          return couponService.getItById(id);
    }
    @PutMapping("/{id}/pause")
    @ApiOperation("暂停优惠券")
    public void pauseCoupon(@PathVariable Long id){
          couponService.pauseCoupon(id);
    }
}
