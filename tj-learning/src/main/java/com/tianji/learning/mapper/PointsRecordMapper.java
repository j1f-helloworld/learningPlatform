package com.tianji.learning.mapper;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Constants;
import com.tianji.learning.domain.po.PointsRecord;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/**
 * <p>
 * 学习积分记录，每个月底清零 Mapper 接口
 * </p>
 *
 * @author j1f
 * @since 2026-04-17
 */
public interface PointsRecordMapper extends BaseMapper<PointsRecord> {
    @Select("select sum(points ) from points_record ${ew.customSqlSegment}")
    Integer queryPointsByType(@Param(Constants.WRAPPER) QueryWrapper<PointsRecord> pointsRecordQueryWrapper);
    @Select("select sum(points) as points,type from points_record ${ew.customSqlSegment} group by type")
    List<PointsRecord> queryPointsByDate(@Param(Constants.WRAPPER) QueryWrapper<PointsRecord> pointsRecordQueryWrapper);
}
