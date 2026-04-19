package com.tianji.learning.handler;

import com.tianji.common.utils.CollUtils;
import com.tianji.common.utils.DateUtils;
import com.tianji.learning.Utils.TableNameContext;
import com.tianji.learning.constants.RedisConstants;
import com.tianji.learning.domain.po.PointsBoard;
import com.tianji.learning.service.IPointsBoardSeasonService;
import com.tianji.learning.service.IPointsBoardService;
import com.xxl.job.core.context.XxlJobHelper;
import com.xxl.job.core.handler.annotation.XxlJob;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.List;

@Slf4j
@Component
@RequiredArgsConstructor
public class PointsBoardPersistentHandler {
    private final StringRedisTemplate stringRedisTemplate;
    private final IPointsBoardService pointsBoardService;
    private final IPointsBoardSeasonService pointsBoardSeasonService;
    @XxlJob("creatTableJob")
    public void createLastSeasonBoard() {
        LocalDateTime localDateTime = LocalDateTime.now().minusMonths(1);
        Integer season=pointsBoardSeasonService.getSeasonByTime(localDateTime);
        if(season==null){
            return;
        }
        pointsBoardService.createLastSeasonTableBoard(season);

    }
    @XxlJob("addDataJob")
    public void addNewDataLastSeasonBoard() {
        LocalDateTime localDateTime = LocalDateTime.now().minusMonths(1);
        String key= RedisConstants.POINTS_BOARD_KEY_PREFIX+localDateTime.format(DateUtils.POINTS_BOARD_SUFFIX_FORMATTER);
        Integer season=pointsBoardSeasonService.getSeasonByTime(localDateTime);
        TableNameContext.set("points_board_"+season);
        int shardIndex = XxlJobHelper.getShardIndex();
        int shardTotal = XxlJobHelper.getShardTotal();
        int pageNo=shardIndex+1;
        int pageSize=1000;
        while (true) {
            List<PointsBoard> list = pointsBoardService.currentSeasonBoardList(key, pageSize, pageNo);
            if (CollUtils.isEmpty(list)) {
                break;
            }
            for (PointsBoard pointsBoard : list) {
                pointsBoard.setId(Long.valueOf(pointsBoard.getRank()));
                pointsBoard.setRank(null);
            }
            pointsBoardService.saveBatch(list);
            pageNo+=shardTotal;
        }
        TableNameContext.clear();
    }
    @XxlJob("clearTableDate")
    public void clearOldDataLastSeasonBoard() {
        LocalDateTime localDateTime = LocalDateTime.now().minusMonths(1);
        String key= RedisConstants.POINTS_BOARD_KEY_PREFIX+localDateTime.format(DateUtils.POINTS_BOARD_SUFFIX_FORMATTER);
        stringRedisTemplate.unlink(key);
    }
}
