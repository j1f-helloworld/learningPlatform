package com.tianji.promotion.service.impl;

import com.tianji.common.exceptions.BadRequestException;
import com.tianji.promotion.constants.PromotionConstants;
import com.tianji.promotion.domain.po.Coupon;
import com.tianji.promotion.domain.po.ExchangeCode;
import com.tianji.promotion.mapper.ExchangeCodeMapper;
import com.tianji.promotion.service.IExchangeCodeService;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.tianji.promotion.utils.CodeUtil;
import org.springframework.data.redis.core.BoundValueOperations;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;

/**
 * <p>
 * 兑换码 服务实现类
 * </p>
 *
 * @author j1f
 * @since 2026-04-19
 */
@Service
public class ExchangeCodeServiceImpl extends ServiceImpl<ExchangeCodeMapper, ExchangeCode> implements IExchangeCodeService {
    private final BoundValueOperations<String, String> stringStringBoundValueOperations;
    private final StringRedisTemplate stringRedisTemplate;
    public ExchangeCodeServiceImpl(StringRedisTemplate stringRedisTemplate) {
        this.stringRedisTemplate = stringRedisTemplate;
        this.stringStringBoundValueOperations= stringRedisTemplate.boundValueOps(PromotionConstants.COUPON_CODE_SERIAL);

    }

    @Override
    @Async("generateExchangeCodeExecutor")
    public void asyncGenerate(Coupon byId) {
        //获取序列号
        Integer totalNum = byId.getTotalNum();
        List<ExchangeCode> list = new ArrayList<>(totalNum);
        Long maxIncrement = stringStringBoundValueOperations.increment(totalNum);
        if (maxIncrement == null) {
            return;
        }
        int i1 = maxIncrement.intValue();
        for (int i = i1-totalNum+1; i <= totalNum; i++) {
            //生成兑换码
            String s = CodeUtil.generateCode(i, byId.getId());
            ExchangeCode exchangeCode = new ExchangeCode();
            exchangeCode.setCode(s);
            exchangeCode.setId(i);
            exchangeCode.setExchangeTargetId(byId.getId());
            exchangeCode.setExpiredTime(byId.getIssueEndTime());
            list.add(exchangeCode);
        }
        //保存
        saveBatch(list);
    }

    @Override
    public boolean checkCode(long l, boolean statue) {
        Boolean b = stringRedisTemplate.opsForValue().setBit(PromotionConstants.COUPON_CODE_MAP_KEY, l - 1, statue);
        return b!=null && b;
    }

}
