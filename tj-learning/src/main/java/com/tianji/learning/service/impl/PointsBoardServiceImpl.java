package com.tianji.learning.service.impl;

import com.tianji.api.client.user.UserClient;
import com.tianji.api.dto.user.UserDTO;
import com.tianji.common.utils.CollUtils;
import com.tianji.common.utils.DateUtils;
import com.tianji.common.utils.UserContext;
import com.tianji.learning.constants.RedisConstants;
import com.tianji.learning.domain.po.PointsBoard;
import com.tianji.learning.domain.query.PointsBoardQuery;
import com.tianji.learning.domain.vo.PointsBoardItemVO;
import com.tianji.learning.domain.vo.PointsBoardVO;
import com.tianji.learning.mapper.PointsBoardMapper;
import com.tianji.learning.service.IPointsBoardService;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.BoundZSetOperations;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ZSetOperations;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * <p>
 * 学霸天梯榜 服务实现类
 * </p>
 *
 * @author j1f
 * @since 2026-04-17
 */
@Service
@RequiredArgsConstructor
public class PointsBoardServiceImpl extends ServiceImpl<PointsBoardMapper, PointsBoard> implements IPointsBoardService {
    private final UserClient userClient;
    private final StringRedisTemplate stringRedisTemplate;
    @Override
    public PointsBoardVO getPointsBoard(PointsBoardQuery query) {
        boolean isCurrent=false;
        Long season = query.getSeason();
        LocalDate now = LocalDate.now();
        String key= RedisConstants.POINTS_BOARD_KEY_PREFIX+ now.format(DateUtils.POINTS_BOARD_SUFFIX_FORMATTER);
        isCurrent = (season == null || season == 0);
        PointsBoard myPb=isCurrent?currentSeasonBoard(key):historySeasonBoard(season);
        List<PointsBoard> list=isCurrent?currentSeasonBoardList(key,query.getPageNo(),query.getPageSize()):historySeasonBoardLIst(season);
        PointsBoardVO pointsBoardVO = new PointsBoardVO();
        if(myPb!=null){
            pointsBoardVO.setPoints(myPb.getPoints());
            pointsBoardVO.setRank(myPb.getRank());
        }
        if(CollUtils.isEmpty(list)){
          return pointsBoardVO;
        }
        ArrayList<PointsBoardItemVO> list1 = new ArrayList<>(list.size());
        Set<Long> collect = list.stream().map(PointsBoard::getUserId).collect(Collectors.toSet());
        List<UserDTO> userDTOS = userClient.queryUserByIds(collect);
        if(CollUtils.isEmpty(userDTOS)){
            return pointsBoardVO;
        }
        Map<Long, UserDTO> userDTOMap = userDTOS.stream().collect(Collectors.toMap(UserDTO::getId, u->u));
        for (PointsBoard pointsBoard : list) {
            PointsBoardItemVO pointsBoardItemVO = new PointsBoardItemVO();
            pointsBoardItemVO.setPoints(pointsBoard.getPoints());
            pointsBoardItemVO.setRank(pointsBoard.getRank());
            pointsBoardItemVO.setName(userDTOMap.get(pointsBoard.getUserId()).getName());
            list1.add(pointsBoardItemVO);
        }
        pointsBoardVO.setBoardList(list1);
        return pointsBoardVO;
    }

    @Override
    public void createLastSeasonTableBoard(Integer season) {
        getBaseMapper().createTable("points_board_"+season);
    }

    private List<PointsBoard> historySeasonBoardLIst(Long season) {
        return null;
    }
    @Override
    public List<PointsBoard> currentSeasonBoardList(String key,Integer pageNo,Integer pageSize) {
        int from=(pageNo-1)*pageSize;
        Set<ZSetOperations.TypedTuple<String>> typedTuples = stringRedisTemplate.opsForZSet().reverseRangeWithScores(key, from, from + pageSize - 1);
        if(CollUtils.isEmpty(typedTuples)){
            return CollUtils.emptyList();
        }
        int count=from+1;
        List<PointsBoard> list=new ArrayList<>(typedTuples.size());
        for (ZSetOperations.TypedTuple<String> typedTuple : typedTuples) {
            PointsBoard pointsBoard = new PointsBoard();
            pointsBoard.setRank(count++);
            String value = typedTuple.getValue();
            Double i = typedTuple.getScore();
            if(value==null||i==null){
                continue;
            }
            pointsBoard.setUserId(Long.valueOf(value));
            pointsBoard.setPoints(i.intValue());
            list.add(pointsBoard);
        }
        return list;
    }

    private PointsBoard historySeasonBoard(Long season) {
        return null;
    }

    private PointsBoard currentSeasonBoard(String key) {
        BoundZSetOperations<String, String> stringStringBoundZSetOperations = stringRedisTemplate.boundZSetOps(key);
        String userId = UserContext.getUser().toString();
        Double score = stringStringBoundZSetOperations.score(userId);
        Long l = stringStringBoundZSetOperations.reverseRank(userId);
        PointsBoard pointsBoard = new PointsBoard();
        pointsBoard.setRank(l==null?0:l.intValue()+1);
        pointsBoard.setPoints(score==null?0:score.intValue());
        return pointsBoard;
    }
}
