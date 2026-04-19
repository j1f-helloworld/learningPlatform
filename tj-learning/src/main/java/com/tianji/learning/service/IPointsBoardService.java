package com.tianji.learning.service;

import com.tianji.learning.domain.po.PointsBoard;
import com.baomidou.mybatisplus.extension.service.IService;
import com.tianji.learning.domain.query.PointsBoardQuery;
import com.tianji.learning.domain.vo.PointsBoardVO;

import java.util.List;

/**
 * <p>
 * 学霸天梯榜 服务类
 * </p>
 *
 * @author j1f
 * @since 2026-04-17
 */
public interface IPointsBoardService extends IService<PointsBoard> {

    PointsBoardVO getPointsBoard(PointsBoardQuery query);

    void createLastSeasonTableBoard(Integer season);

    List<PointsBoard> currentSeasonBoardList(String key, Integer page, Integer size);
}
