package com.tianji.promotion.service.impl;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.tianji.api.client.course.CategoryClient;
import com.tianji.api.client.course.CourseClient;
import com.tianji.api.dto.course.CategoryBasicDTO;
import com.tianji.api.dto.course.CourseSimpleInfoDTO;
import com.tianji.common.domain.dto.PageDTO;
import com.tianji.common.exceptions.BadRequestException;
import com.tianji.common.exceptions.BizIllegalException;
import com.tianji.common.utils.*;
import com.tianji.promotion.constants.PromotionConstants;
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
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.tianji.promotion.service.IExchangeCodeService;
import com.tianji.promotion.service.IUserCouponService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import javax.validation.Valid;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

/**
 * <p>
 * 优惠券的规则信息 服务实现类
 * </p>
 *
 * @author j1f
 * @since 2026-04-19
 */
@Service
@RequiredArgsConstructor
public class CouponServiceImpl extends ServiceImpl<CouponMapper, Coupon> implements ICouponService {
    private final ICouponScopeService couponScopeService;
    private final IExchangeCodeService exchangeCodeService;
    private final IUserCouponService userCouponService;
    private final CategoryClient categoryClient;
    private final CourseClient courseClient;
    private final StringRedisTemplate redisTemplate;

    @Override
    @Transactional
    public void createCoupon(CouponFormDTO couponFormDTO) {
        //保存优惠卷
        Coupon coupon = BeanUtils.copyProperties(couponFormDTO, Coupon.class);
        save(coupon);
        Long id = coupon.getId();
        //保存优惠卷规则
        if(!couponFormDTO.getSpecific()){
            return;
        }
        List<Long> scopes = couponFormDTO.getScopes();
        if(CollUtils.isEmpty(scopes)){
            return;
        }
        List<CouponScope> collect = scopes.stream().map(bizId -> new CouponScope().setBizId(bizId).setCouponId(id)).collect(Collectors.toList());
        couponScopeService.saveBatch(collect);
    }

    @Override
    public PageDTO<CouponPageVO> pageCoupon(CouponQuery couponQuery) {
        Integer type = couponQuery.getType();
        Integer status = couponQuery.getStatus();
        String name = couponQuery.getName();
        Page<Coupon> page = lambdaQuery()
                .eq(type != null, Coupon::getDiscountType, couponQuery.getType())
                .eq(status != null, Coupon::getStatus, couponQuery.getStatus())
                .like(StringUtils.isNotBlank(name), Coupon::getName, couponQuery.getName())
                .page(couponQuery.toMpPageDefaultSortByCreateTimeDesc());
        List<Coupon> records = page.getRecords();
        if(CollUtils.isEmpty(records)){
            return PageDTO.empty(page);
        }
        List<CouponPageVO> couponPageVOS = BeanUtils.copyList(records, CouponPageVO.class);
        return PageDTO.of(page,couponPageVOS);
    }

    @Override
    @Transactional
    public void issueCoupon( CouponIssueFormDTO dto) {
        Coupon byId = getById(dto.getId());
        if(byId == null){
            throw new BadRequestException("优惠券不存在");
        }
        if(byId.getStatus()!= CouponStatus.DRAFT&&byId.getStatus()!=CouponStatus.PAUSE) {
            throw new BadRequestException("优惠券状态不正确");
        }
        LocalDateTime issueBeginTime = dto.getIssueBeginTime();
        LocalDateTime now = LocalDateTime.now();
        boolean ifBegin= issueBeginTime==null||!issueBeginTime.isAfter(now);
        Coupon coupon = BeanUtils.copyBean(dto, Coupon.class);
        if(ifBegin) {
            coupon.setStatus(CouponStatus.ISSUING);
            coupon.setIssueBeginTime(now);
        }else {
           coupon.setStatus(CouponStatus.UN_ISSUE);
        }
        updateById(coupon);
        if(ifBegin){
            HashMap<String, String> hashMap = new HashMap<>(4);
            hashMap.put("issueBeginTime",String.valueOf(DateUtils.toEpochMilli(coupon.getIssueBeginTime())));
            hashMap.put("issueEndTime", String.valueOf(DateUtils.toEpochMilli(coupon.getIssueEndTime())));
            hashMap.put("totalNum",coupon.getTotalNum().toString());
            hashMap.put("userLimit",coupon.getUserLimit().toString());
            redisTemplate.opsForHash().putAll(PromotionConstants.COUPON_CACHE_KEY_PREFIX+coupon.getId(),hashMap);
        }
        //是否生成兑换码
        if(byId.getObtainWay()== ObtainType.ISSUE&&byId.getStatus()==CouponStatus.DRAFT){
            byId.setIssueEndTime(coupon.getIssueEndTime());
             exchangeCodeService.asyncGenerate(byId);
        }
    }

    @Override
    public List<CouponVO> listCoupon() {
        List<Coupon> couponList = lambdaQuery()
                .eq(Coupon::getStatus, CouponStatus.ISSUING)
                .eq(Coupon::getObtainWay, ObtainType.PUBLIC)
                .list();
        if(CollUtils.isEmpty(couponList)){
            return CollUtils.emptyList();
        }
        List<Long> couponIds = couponList.stream().map(Coupon::getId).collect(Collectors.toList());
        List<UserCoupon> userCoupons = userCouponService.lambdaQuery()
                .eq(UserCoupon::getUserId, UserContext.getUser())
                .in(UserCoupon::getCouponId, couponIds)
                .list();
        Map<Long, Long> collect = userCoupons.stream().collect(Collectors.groupingBy(UserCoupon::getCouponId, Collectors.counting()));
        Map<Long, Long> collect1 = userCoupons.stream().filter(uc->uc.getStatus()== UserCouponStatus.UNUSED).collect(Collectors.groupingBy(UserCoupon::getCouponId, Collectors.counting()));
        ArrayList<CouponVO> couponVOS = new ArrayList<>();
        for (Coupon coupon : couponList) {
            CouponVO couponVO = BeanUtils.copyBean(coupon, CouponVO.class);
            couponVO.setAvailable(coupon.getIssueNum()<coupon.getTotalNum()
                            && collect.getOrDefault(coupon.getId(),0L)<coupon.getUserLimit()
            );
            couponVO.setReceived(collect1.getOrDefault(coupon.getId(),0L)>0);
            couponVOS.add(couponVO);
        }
        return couponVOS;
    }

    @Override
    public void updateCoupon(CouponFormDTO couponFormDTO) {
        Long id = couponFormDTO.getId();
        Coupon coupon = lambdaQuery()
                .eq(Coupon::getId, id)
                .eq(Coupon::getStatus, CouponStatus.DRAFT)
                .one();
        if(coupon==null){
            throw new BizIllegalException("优惠券不存在或不支持发放");
        }
        BeanUtils.copyProperties(couponFormDTO,coupon);
        updateById(coupon);
    }

    @Override
    public void removeItById(Long id) {
        Coupon one = lambdaQuery()
                .eq(Coupon::getId, id)
                .eq(Coupon::getStatus, CouponStatus.DRAFT)
                .one();
        if(one==null){
            throw new BizIllegalException("优惠券不存在或不支持删除");
        }
        removeById(id);
    }

    @Override
    public CouponDetailVO getItById(Long id) {
        Coupon coupon = getById(id);
        CouponDetailVO couponDetailVO = new CouponDetailVO();
        BeanUtils.copyProperties(coupon,couponDetailVO);
        List<CouponScope> list = couponScopeService.lambdaQuery()
                .eq(CouponScope::getCouponId, coupon.getId())
                .list();
        List<CouponScopeVO> couponScopeVOS = new ArrayList<>(list.size());
        Set<Long> typeSet = list.stream().filter(c->c.getType()==1).map(CouponScope::getBizId).collect(Collectors.toSet());
        Set<Long> courseSet = list.stream().filter(c->c.getType()==0).map(CouponScope::getBizId).collect(Collectors.toSet());
        if(CollUtils.isEmpty(typeSet)&&CollUtils.isEmpty(courseSet)){
             throw new BadRequestException("优惠券作用范围为空");
        }
        List<CourseSimpleInfoDTO> simpleInfoList = courseClient.getSimpleInfoList(courseSet);
        Map<Long, String> courseMap = simpleInfoList.stream().collect(Collectors.toMap(CourseSimpleInfoDTO::getId, CourseSimpleInfoDTO::getName));
        List<CategoryBasicDTO> allOfOneLevel = categoryClient.getAllOfOneLevel();
        Map<Long, String> nameMap = allOfOneLevel.stream().collect(Collectors.toMap(CategoryBasicDTO::getId, CategoryBasicDTO::getName));
        for (CouponScope couponScope : list) {
             CouponScopeVO couponScopeVO = new CouponScopeVO();
             couponScopeVO.setId(couponScope.getId());
             if(courseMap.containsKey(couponScope.getBizId())) {
                 couponScopeVO.setName(courseMap.get(couponScope.getBizId()));
             }
             if(nameMap.containsKey(couponScope.getBizId())) {
                 couponScopeVO.setName(nameMap.get(couponScope.getBizId()));
             }
             couponScopeVOS.add(couponScopeVO);
        }
        couponDetailVO.setScopes(couponScopeVOS);
        return couponDetailVO;
    }

    @Override
    @Transactional
    public void pauseCoupon(Long id) {
        Coupon one = lambdaQuery()
                .eq(Coupon::getId, id)
                .in(Coupon::getStatus,CouponStatus.UN_ISSUE,CouponStatus.ISSUING)
                .one();
        if(one == null) {
            throw new BadRequestException("优惠券不存在");
        }
        one.setStatus(CouponStatus.PAUSE);
        updateById(one);
        redisTemplate.delete(PromotionConstants.COUPON_CACHE_KEY_PREFIX + id);
    }
}
