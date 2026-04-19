package com.tianji.learning.service.impl;

import com.tianji.common.autoconfigure.mq.RabbitMqHelper;
import com.tianji.common.constants.MqConstants;
import com.tianji.common.utils.BooleanUtils;
import com.tianji.common.utils.CollUtils;
import com.tianji.common.utils.DateUtils;
import com.tianji.common.utils.UserContext;
import com.tianji.learning.constants.RedisConstants;
import com.tianji.learning.domain.vo.SignResultVO;
import com.tianji.learning.mq.message.SignInMessage;
import com.tianji.learning.service.ISignRecordService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.connection.BitFieldSubCommands;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.util.CollectionUtils;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

@Service
@RequiredArgsConstructor
public class ISignRecordServiceImpl implements ISignRecordService {
    private final StringRedisTemplate redisTemplate;
    private final RabbitMqHelper rabbitMqHelper;
    @Override
    public SignResultVO addSignRecord() {
        //签到
        Long userId = UserContext.getUser();
        LocalDate now = LocalDate.now();
        String key= RedisConstants.SIGN_RECORD_KEY_PREFIX+userId+now.format(DateUtils.SIGN_DATE_SUFFIX_FORMATTER);
        int offset = now.getDayOfMonth() - 1;
        Boolean b = redisTemplate.opsForValue().setBit(key, offset, true);
        if (BooleanUtils.isTrue(b)) {
           throw new RuntimeException("重复签到");
        }
        //记录签到次数
        int signDays=countSignDays(key,offset+1);
        //记录签到得分
        int bonusPoints = 0;
        switch (signDays){
            case 7:
                bonusPoints=10;
                break;
            case 14:
                bonusPoints=20;
                break;
            case 28:
                bonusPoints=40;
                break;
        }
        rabbitMqHelper.send(
                MqConstants.Exchange.LEARNING_EXCHANGE,
                MqConstants.Key.SIGN_IN,
                SignInMessage.of(userId, bonusPoints+1)
        );
        //返回
        SignResultVO signResultVO = new SignResultVO();
        signResultVO.setSignDays(signDays);
        signResultVO.setRewardPoints(bonusPoints);
        return signResultVO;
    }

    @Override
    public List<Integer> getSignRecord() {
        Long userId = UserContext.getUser();
        LocalDate now = LocalDate.now();
        String key= RedisConstants.SIGN_RECORD_KEY_PREFIX+userId+now.format(DateUtils.SIGN_DATE_SUFFIX_FORMATTER);
        ArrayList<Integer> list = new ArrayList<>(now.getDayOfMonth());
        List<Long> longs = redisTemplate.opsForValue().
                bitField(key, BitFieldSubCommands.create()
                        .get(BitFieldSubCommands.BitFieldType
                                .unsigned(now.getDayOfMonth()))
                        .valueAt(0));
        if (CollUtils.isEmpty(longs)) {
            return new ArrayList<>(Collections.nCopies(now.getDayOfMonth(), 0));
        }
        int l = longs.get(0).intValue();
        for(int i=0;i<now.getDayOfMonth();i++){
            list.add(l&1);
            l>>>=1;
        }
        return list;
    }

    private int countSignDays(String key, int offset) {
        //获取当前签到记录
        int count=0;
        List<Long> longs = redisTemplate.opsForValue().
                bitField(key, BitFieldSubCommands.create()
                        .get(BitFieldSubCommands.BitFieldType
                                .unsigned(offset))
                        .valueAt(0));
        if (CollectionUtils.isEmpty(longs)) {
            return count;
        }
        int l = longs.get(0).intValue();
        while((l&1)==1){
            count++;
            l>>>=1;
        }
        return count;
       }
}
