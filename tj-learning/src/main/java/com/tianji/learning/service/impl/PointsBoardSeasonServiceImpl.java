package com.tianji.learning.service.impl;

import com.tianji.learning.domain.po.PointsBoardSeason;
import com.tianji.learning.mapper.PointsBoardSeasonMapper;
import com.tianji.learning.service.IPointsBoardSeasonService;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.Optional;

/**
 * <p>
 *  服务实现类
 * </p>
 *
 * @author j1f
 * @since 2026-04-17
 */
@Service
public class PointsBoardSeasonServiceImpl extends ServiceImpl<PointsBoardSeasonMapper, PointsBoardSeason> implements IPointsBoardSeasonService {

    @Override
    public Integer getSeasonByTime(LocalDateTime localDateTime) {
        Optional<PointsBoardSeason> pointsBoardSeason = lambdaQuery()
                .le(PointsBoardSeason::getBeginTime, localDateTime)
                .ge(PointsBoardSeason::getEndTime, localDateTime)
                .oneOpt();
        return pointsBoardSeason.map(PointsBoardSeason::getId).orElse(null);
    }
}
