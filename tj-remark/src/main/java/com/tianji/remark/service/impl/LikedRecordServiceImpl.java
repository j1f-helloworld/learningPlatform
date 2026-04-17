package com.tianji.remark.service.impl;

import com.tianji.api.dto.remark.LikeTimesDTO;
import com.tianji.common.autoconfigure.mq.RabbitMqHelper;
import com.tianji.common.exceptions.BadRequestException;
import com.tianji.common.utils.CollUtils;
import com.tianji.common.utils.StringUtils;
import com.tianji.common.utils.UserContext;
import com.tianji.remark.constants.RedisConstants;
import com.tianji.remark.domain.dto.LikeRecordFormDTO;
import com.tianji.remark.domain.po.LikedRecord;
import com.tianji.remark.mapper.LikedRecordMapper;
import com.tianji.remark.service.ILikedRecordService;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataAccessException;
import org.springframework.data.redis.connection.RedisConnection;
import org.springframework.data.redis.connection.StringRedisConnection;
import org.springframework.data.redis.core.RedisCallback;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ZSetOperations;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static com.tianji.common.constants.MqConstants.Exchange.LIKE_RECORD_EXCHANGE;
import static com.tianji.common.constants.MqConstants.Key.LIKED_TIMES_KEY_TEMPLATE;

/**
 * <p>
 * 点赞记录表 服务实现类
 * </p>
 *
 * @author j1f
 * @since 2026-04-14
 */
@Service
@RequiredArgsConstructor
public class LikedRecordServiceImpl extends ServiceImpl<LikedRecordMapper, LikedRecord> implements ILikedRecordService {
    private final RabbitMqHelper rabbitMqHelper;
    private final StringRedisTemplate redisTemplate;
    @Override
    public void addLikeRecord(LikeRecordFormDTO likeRecordDto) {
        if(likeRecordDto==null){
            throw new BadRequestException("点赞记录不能为空");
        }
        boolean success=likeRecordDto.getLiked()?like(likeRecordDto):unlike(likeRecordDto);
        if(!success){
            return;
        }
        Long count = redisTemplate.opsForSet().size(RedisConstants.LIKES_BIZ_KEY_PREFIX+likeRecordDto.getBizId());
        if (count == null) {
            return;
        }
        //缓存
        redisTemplate.opsForZSet().add(RedisConstants.LIKES_TIMES_KEY_PREFIX+likeRecordDto.getBizType(),
                                           likeRecordDto.getBizId().toString(),
                                          count);

    }

    @Override
    @Transactional
    public Set<Long> getLikeRecordList(List<Long> bizIds) {
        Long userId = UserContext.getUser();
        HashSet<Long> set = new HashSet<>();
        List<Object> objects = redisTemplate.executePipelined(new RedisCallback<Object>() {
            @Override
            public Object doInRedis(RedisConnection connection) throws DataAccessException {
                StringRedisConnection connection1 = (StringRedisConnection) connection;
                for (Long bizId : bizIds) {
                    String key = RedisConstants.LIKES_BIZ_KEY_PREFIX + bizId;
                    connection1.sIsMember(key, userId.toString());
                }
                return null;
            }
        });
        for(int i=0;i<objects.size();i++){
            if((Boolean)objects.get(i)){
                set.add(bizIds.get(i));
            }
        }
        return set;
    }

    @Override
    public void checkLikedTimes(String bizType, Long times) {
        Set<ZSetOperations.TypedTuple<String>> typedTuples = redisTemplate.opsForZSet().popMin(RedisConstants.LIKES_TIMES_KEY_PREFIX + bizType, times);
        if (CollUtils.isEmpty(typedTuples)) {
            return;
        }
        List<LikeTimesDTO> list=new ArrayList<>(typedTuples.size());
        for (ZSetOperations.TypedTuple<String> typedTuple : typedTuples) {
            String Id = typedTuple.getValue();
            Double likedTimes = typedTuple.getScore();
            if(Id==null||likedTimes==null){
                continue;
            }
            list.add(LikeTimesDTO.of(likedTimes.intValue(),Long.valueOf(Id)));
        }
        rabbitMqHelper.send(
                LIKE_RECORD_EXCHANGE,
                StringUtils.format(LIKED_TIMES_KEY_TEMPLATE,bizType),
                list
        );
    }

    private boolean unlike(LikeRecordFormDTO likeRecordDto) {
        Long user = UserContext.getUser();
        Long bizId = likeRecordDto.getBizId();
        String key= RedisConstants.LIKES_BIZ_KEY_PREFIX+bizId;
        Long add = redisTemplate.opsForSet().remove(key, user.toString());
        return add!=null&&add==1;
    }

    private boolean like(LikeRecordFormDTO likeRecordDto) {
        Long user = UserContext.getUser();
        Long bizId = likeRecordDto.getBizId();
        String key= RedisConstants.LIKES_BIZ_KEY_PREFIX+bizId;
        Long add = redisTemplate.opsForSet().add(key, user.toString());
        return add!=null&&add==1;
    }
}
