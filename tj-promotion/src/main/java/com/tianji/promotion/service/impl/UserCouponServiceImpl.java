package com.tianji.promotion.service.impl;

import cn.hutool.core.bean.copier.CopyOptions;
import com.tianji.common.autoconfigure.mq.RabbitMqHelper;
import com.tianji.common.constants.MqConstants;
import com.tianji.common.exceptions.BadRequestException;
import com.tianji.common.utils.BeanUtils;
import com.tianji.common.utils.CollUtils;
import com.tianji.common.utils.UserContext;
import com.tianji.promotion.constants.PromotionConstants;
import com.tianji.promotion.domain.dto.UserCouponDTO;
import com.tianji.promotion.domain.po.Coupon;
import com.tianji.promotion.domain.po.ExchangeCode;
import com.tianji.promotion.domain.po.UserCoupon;
import com.tianji.promotion.enums.ExchangeCodeStatus;
import com.tianji.promotion.mapper.CouponMapper;
import com.tianji.promotion.mapper.UserCouponMapper;
import com.tianji.promotion.service.IExchangeCodeService;
import com.tianji.promotion.service.IUserCouponService;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.tianji.promotion.utils.CodeUtil;
import com.tianji.promotion.utils.RedissonLock;
import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Map;

/**
 * <p>
 * 用户领取优惠券的记录，是真正使用的优惠券信息 服务实现类
 * </p>
 *
 * @author j1f
 * @since 2026-04-21
 */
@Service
@RequiredArgsConstructor
public class UserCouponServiceImpl extends ServiceImpl<UserCouponMapper, UserCoupon> implements IUserCouponService {
    private final IExchangeCodeService exchangeCodeService;
    private final CouponMapper couponMapper;
    private final StringRedisTemplate stringRedisTemplate;
    private final RabbitMqHelper mqHelper;
    @Override
    @Transactional
    @RedissonLock(name = "lock:coupon:#{userId}")
    public void receiveCoupon(Long couponId, Long userId) {
        Coupon coupon=queryCouponCacheById(couponId);
        if (coupon == null) {
            throw new BadRequestException("优惠券不存在");
        }
        LocalDateTime now = LocalDateTime.now();
        if (now.isAfter(coupon.getIssueEndTime()) || now.isBefore(coupon.getIssueBeginTime())){
            throw new BadRequestException("优惠券不在日期内");
        }
        if(coupon.getTotalNum()<=0){
            throw new BadRequestException("优惠券已被领完");
        }
        String key=PromotionConstants.USER_COUPON_CACHE_KEY_PREFIX+couponId;
        Long increment = stringRedisTemplate.opsForHash().increment(key, userId.toString(), 1);
        if (increment > coupon.getUserLimit()){
             throw new BadRequestException("优惠券领取次数超过限制");
        }
        stringRedisTemplate.opsForHash().increment(PromotionConstants.COUPON_CACHE_KEY_PREFIX + couponId, "totalNum", -1);
        UserCouponDTO uc = new UserCouponDTO();
        uc.setUserId(userId);
        uc.setCouponId(couponId);
        mqHelper.send(MqConstants.Exchange.PROMOTION_EXCHANGE,MqConstants.Key.COUPON_RECEIVE,uc);
    }

    private Coupon queryCouponCacheById(Long couponId) {
        Map<Object, Object> entries = stringRedisTemplate.opsForHash().entries(PromotionConstants.COUPON_CACHE_KEY_PREFIX + couponId);
        if(CollUtils.isEmpty(entries)){
            return null;
        }
        Coupon coupon = BeanUtils.mapToBean(entries, Coupon.class, false, CopyOptions.create());
        coupon.setId(couponId);
        return coupon;
    }

    @Transactional
    public void checkAndAdd(UserCouponDTO userCouponDTO) {
        Coupon coupon = couponMapper.selectById(userCouponDTO.getCouponId());
        if (coupon == null) {
            throw new BadRequestException("优惠券不存在");
        }
            int incr = couponMapper.incr(userCouponDTO.getCouponId());
            if (incr == 0) {
                throw new BadRequestException("领取失败，稍后再试哦");
            }
            saveUserCoupon(coupon, userCouponDTO.getUserId());
    }

    @Override
    @Transactional
    public void exchangeCoupon(String code) {
        //todosssssssssssssssssssssssssssssssssssssssssss
        //校验兑换码
        long l = CodeUtil.parseCode(code);
        //是否兑换
        boolean exchange = exchangeCodeService.checkCode(l, true);
        if(exchange){
           throw new BadRequestException("兑换码已使用");
        }
        try{
            //查询
            ExchangeCode byId = exchangeCodeService.getById(l);
            if(byId==null){
                throw new BadRequestException("兑换码不存在");
            }
            //是否过期
            LocalDateTime now = LocalDateTime.now();
            if(byId.getExpiredTime().isBefore(now)){
                throw new BadRequestException("兑换码已过期");
            }
            //限领校验
            Coupon coupon = couponMapper.selectById(byId.getExchangeTargetId());
            Long userId = UserContext.getUser();
//          checkAndAdd(coupon.getId(),coupon,now,userId);
            //数据库写
            exchangeCodeService.lambdaUpdate()
                    .eq(ExchangeCode::getUserId,UserContext.getUser())
                    .eq(ExchangeCode::getExchangeTargetId,coupon.getId())
                    .set(ExchangeCode::getStatus, ExchangeCodeStatus.USED)
                    .update();
        }catch (Exception e){
            exchangeCodeService.checkCode(l, false);
            throw e;
        }
    }

    public void saveUserCoupon(Coupon coupon,Long userId){
        UserCoupon userCoupon = new UserCoupon();
        userCoupon.setCouponId(coupon.getId());
        userCoupon.setUserId(userId);
        LocalDateTime now = LocalDateTime.now();
        LocalDateTime termBeginTime = coupon.getTermBeginTime();
        LocalDateTime termEndTime = coupon.getTermEndTime();
        if(termBeginTime==null){
            termBeginTime = now;
            termEndTime = now.plusDays(coupon.getTermDays());
        }
        userCoupon.setTermBeginTime(termBeginTime);
        userCoupon.setTermEndTime(termEndTime);
        save(userCoupon);
    }
}
