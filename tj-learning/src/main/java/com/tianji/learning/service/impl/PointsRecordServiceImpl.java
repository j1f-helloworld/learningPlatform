package com.tianji.learning.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.tianji.common.utils.CollUtils;
import com.tianji.common.utils.DateUtils;
import com.tianji.common.utils.UserContext;
import com.tianji.learning.constants.RedisConstants;
import com.tianji.learning.domain.po.PointsRecord;
import com.tianji.learning.domain.vo.PointsStatisticsVO;
import com.tianji.learning.enums.PointsRecordType;
import com.tianji.learning.mapper.PointsRecordMapper;
import com.tianji.learning.service.IPointsRecordService;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * <p>
 * 学习积分记录，每个月底清零 服务实现类
 * </p>
 *
 * @author j1f
 * @since 2026-04-17
 */
@Service
@RequiredArgsConstructor
public class PointsRecordServiceImpl extends ServiceImpl<PointsRecordMapper, PointsRecord> implements IPointsRecordService {
    private final StringRedisTemplate template;

    @Override
    public void addPoints(Long userId,int points,PointsRecordType pointsRecordType) {
        int maxPoints = pointsRecordType.getMaxPoints();
        LocalDateTime now = LocalDateTime.now();
        int realPoints=points;
        if(maxPoints>0){
            LocalDateTime dayStartTime = DateUtils.getDayStartTime(now);
            LocalDateTime dayEndTime = DateUtils.getDayEndTime(now);
            //有上限
            int currentPoints= queryPointsByType(userId,pointsRecordType,dayStartTime,dayEndTime);
            if(currentPoints>maxPoints){
                return;
            }
            if(currentPoints+points>maxPoints){
                 realPoints=maxPoints-currentPoints;
            }
        }
        PointsRecord pointsRecord = new PointsRecord();
        pointsRecord.setUserId(userId);
        pointsRecord.setPoints(realPoints);
        pointsRecord.setType(pointsRecordType);
        save(pointsRecord);
        String key= RedisConstants.POINTS_BOARD_KEY_PREFIX+now.format(DateUtils.POINTS_BOARD_SUFFIX_FORMATTER);
        template.opsForZSet().incrementScore(key,userId.toString(),realPoints);
    }

    @Override
    public List<PointsStatisticsVO> getTodayPoints() {
        Long userId = UserContext.getUser();
        LocalDateTime now = LocalDateTime.now();
        LocalDateTime dayStartTime = DateUtils.getDayStartTime(now);
        LocalDateTime dayEndTime = DateUtils.getDayEndTime(now);
        QueryWrapper<PointsRecord> pointsRecordQueryWrapper = new QueryWrapper<>();
        pointsRecordQueryWrapper.lambda()
                .eq(PointsRecord::getUserId,userId)
                .between(PointsRecord::getCreateTime,dayStartTime,dayEndTime);
        List<PointsRecord> pr=getBaseMapper().queryPointsByDate(pointsRecordQueryWrapper);
        if(CollUtils.isEmpty(pr)){
            return CollUtils.emptyList();
        }
        List<PointsStatisticsVO> pointsStatisticsVOS=new ArrayList<>(pr.size());
        for (PointsRecord record : pr) {
            PointsStatisticsVO pointsStatisticsVO = new PointsStatisticsVO();
            pointsStatisticsVO.setPoints(record.getPoints());
            pointsStatisticsVO.setType(record.getType().getDesc());
            pointsStatisticsVO.setMaxPoints(record.getType().getMaxPoints());
            pointsStatisticsVOS.add(pointsStatisticsVO);
        }
        return pointsStatisticsVOS;
    }

    private int queryPointsByType(Long userId, PointsRecordType pointsRecordType, LocalDateTime dayStartTime, LocalDateTime dayEndTime) {
        QueryWrapper<PointsRecord> pointsRecordQueryWrapper = new QueryWrapper<>();
        pointsRecordQueryWrapper
                .lambda()
                .eq(PointsRecord::getUserId,userId)
                .eq(pointsRecordType!=null,PointsRecord::getType,pointsRecordType)
                .between(dayStartTime!=null&&dayEndTime!=null,PointsRecord::getCreateTime,dayStartTime,dayEndTime);
        Integer i = getBaseMapper().queryPointsByType(pointsRecordQueryWrapper);
        return i==null?0:i;
    }
}
