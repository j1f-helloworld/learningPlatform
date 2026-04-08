package com.tianji.learning.mapper;

import com.tianji.learning.domain.po.LearningLesson;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;

/**
 * <p>
 * 学生课程表 Mapper 接口
 * </p>
 *
 * @author j1f
 * @since 2026-04-08
 */
@Mapper
public interface LearningLessonMapper extends BaseMapper<LearningLesson> {

}
