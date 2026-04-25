package com.tianji.promotion.service.impl;

import com.tianji.api.dto.promotion.CouponDiscountDTO;
import com.tianji.api.dto.promotion.OrderCourseDTO;
import com.tianji.common.utils.CollUtils;
import com.tianji.common.utils.UserContext;
import com.tianji.promotion.domain.po.Coupon;
import com.tianji.promotion.domain.po.CouponScope;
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

@Service
@Slf4j
@RequiredArgsConstructor
public class DiscountServiceImpl implements IDiscountService {
    private final Executor discountSolutionExecutor;
    private final UserCouponMapper userCouponMapper;
    private final ICouponScopeService couponScopeService;
    @Override
    public List<CouponDiscountDTO> findDiscountSolution(List<OrderCourseDTO> orderCourseDTOS) {
        //查询我的可用
        Long userId = UserContext.getUser();
        List<Coupon> couponList=userCouponMapper.queryUserCoupon(userId);
        if(CollUtils.isEmpty(couponList)){
            return CollUtils.emptyList();
        }
        //初步筛选
        int sum = orderCourseDTOS.stream().mapToInt(OrderCourseDTO::getPrice).sum();
        List<Coupon> couponAv = couponList.stream().filter(c -> DiscountStrategy.getDiscount(c.getDiscountType()).canUse(sum, c)).collect(Collectors.toList());
        if(CollUtils.isEmpty(couponAv)){
            return CollUtils.emptyList();
        }
        Map<Coupon,List<OrderCourseDTO>> re= findAvailableCoupon(couponAv,orderCourseDTOS);
        if(CollUtils.isEmpty(re)){
            return CollUtils.emptyList();
        }
        couponAv=new ArrayList<>(re.keySet());
        //计算明细
        List<List<Coupon>> solution = PermuteUtil.permute(couponAv);
        for (Coupon coupon : couponAv) {
            solution.add(List.of(coupon));
        }
        List<CouponDiscountDTO>  couponDiscountDTOS=Collections.synchronizedList(new ArrayList<>(solution.size()));
        //闭锁
        CountDownLatch countDownLatch=new CountDownLatch(solution.size());
        for(List<Coupon> coupons:solution){
            CompletableFuture.supplyAsync(() -> calculatorDiscount(re,orderCourseDTOS,coupons),discountSolutionExecutor)
                    .thenAccept(
                            dto->{
                                couponDiscountDTOS.add(dto);
                                countDownLatch.countDown();
                            }
                    );
        }
        try {
            countDownLatch.await(1, TimeUnit.SECONDS);
        } catch (InterruptedException e) {
            log.error("计算优惠方案超时",e);
        }
        return findBeastDiscount(couponDiscountDTOS);
    }

    private List<CouponDiscountDTO> findBeastDiscount(List<CouponDiscountDTO> couponDiscountDTOS) {
        Map<String, CouponDiscountDTO> moreDiscountMap = new HashMap<>();
        Map<Integer, CouponDiscountDTO> lessCouponMap = new HashMap<>();
        for (CouponDiscountDTO solution : couponDiscountDTOS) {
            String collect = solution.getIds().stream().sorted(Long::compare).map(String::valueOf).collect(Collectors.joining(","));
            CouponDiscountDTO couponDiscountDTO = moreDiscountMap.get(collect);
            if (couponDiscountDTO != null && couponDiscountDTO.getDiscountAmount() >= solution.getDiscountAmount()) {
                continue;
            }
            couponDiscountDTO = lessCouponMap.get(solution.getDiscountAmount());
            if (solution.getIds().size() > 1 && couponDiscountDTO != null && couponDiscountDTO.getIds().size() <= solution.getIds().size()) {
                continue;
            }
            moreDiscountMap.put(collect, solution);
            lessCouponMap.put(solution.getDiscountAmount(), solution);
        }
        Collection<CouponDiscountDTO> bestSolutions = CollUtils.intersection(moreDiscountMap.values(), lessCouponMap.values());
        return bestSolutions.stream()
                .sorted(Comparator.comparingInt(CouponDiscountDTO::getDiscountAmount).reversed())
                .collect(Collectors.toList());
    }

    private CouponDiscountDTO calculatorDiscount(Map<Coupon, List<OrderCourseDTO>> re, List<OrderCourseDTO> orderCourseDTOS, List<Coupon> solutions) {
            CouponDiscountDTO couponDiscountDTO =new CouponDiscountDTO();
        Map<Long, Integer> idToDicountMap = orderCourseDTOS.stream().collect(Collectors.toMap(OrderCourseDTO::getId, c -> 0));
        for (Coupon solution : solutions) {
            List<OrderCourseDTO> orderCourse = re.get(solution);
            int total = orderCourse.stream().mapToInt(c -> c.getPrice() - idToDicountMap.get(c.getId())).sum();
            Discount discount = DiscountStrategy.getDiscount(solution.getDiscountType());
            if (!discount.canUse(total,solution)) {
                continue;
            }
            int calculateDiscount = discount.calculateDiscount(total, solution);
            calculateDetail(idToDicountMap, orderCourse,total,calculateDiscount);
            couponDiscountDTO.getIds().add(solution.getId());
            couponDiscountDTO.getRules().add(discount.getRule(solution));
            couponDiscountDTO.setDiscountAmount(couponDiscountDTO.getDiscountAmount() + calculateDiscount);
        }
        return couponDiscountDTO;
    }

    private void calculateDetail(Map<Long, Integer> idToDicountMap, List<OrderCourseDTO> orderCourse, int total, int calculateDiscount) {
        int i=0;
        int remain = calculateDiscount;
        int dicount=0;
        for (OrderCourseDTO orderCourseDTO : orderCourse) {
            i++;
            if(i==orderCourse.size()){
                dicount = remain;
            }else{
                dicount = orderCourseDTO.getPrice() * calculateDiscount / total;
                remain-=dicount;
            }
            idToDicountMap.put(orderCourseDTO.getId(), dicount+idToDicountMap.get(orderCourseDTO.getId()));
        }
    }

    private Map<Coupon, List<OrderCourseDTO>> findAvailableCoupon(List<Coupon> coupon, List<OrderCourseDTO> orderCourseDTOS) {
        Map<Coupon,List<OrderCourseDTO>> re=new HashMap<>(coupon.size());
        for (Coupon c : coupon) {
            List<OrderCourseDTO> collectAvailable=orderCourseDTOS;
            if (c.getSpecific()) {
                //限定课程
                List<CouponScope> couponScopes = couponScopeService.
                        lambdaQuery()
                        .eq(CouponScope::getCouponId, c.getId())
                        .list();
                Set<Long> bizIds = couponScopes.stream().map(CouponScope::getBizId).collect((Collectors.toSet()));
                 collectAvailable= orderCourseDTOS.stream().filter(o -> bizIds.contains(o.getCateId())).collect(Collectors.toList());
            }
            if(CollUtils.isEmpty(collectAvailable)){
                continue;
            }
            int totalAmount=collectAvailable.stream().mapToInt(OrderCourseDTO::getPrice).sum();
            if (DiscountStrategy.getDiscount(c.getDiscountType()).canUse(totalAmount,c)) {
                re.put(c,collectAvailable);
            }
        }
        return re;
    }
}
