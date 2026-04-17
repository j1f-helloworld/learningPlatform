package com.tianji.learning.service;

import com.tianji.api.dto.leanring.LearningLessonDTO;
import com.tianji.common.domain.dto.PageDTO;
import com.tianji.common.domain.query.PageQuery;
import com.tianji.learning.domain.dto.LearningPlanDTO;
import com.tianji.learning.domain.po.LearningLesson;
import com.baomidou.mybatisplus.extension.service.IService;
import com.tianji.learning.domain.vo.LearningLessonVO;
import com.tianji.learning.domain.vo.LearningPlanPageVO;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * <p>
 * 学生课程表 服务类
 * </p>
 *
 * @author j1f
 * @since 2026-04-08
 */
@Service
public interface ILearningLessonService extends IService<LearningLesson> {
    void addLesson(Long userId, List<Long> courseIds);
    PageDTO<LearningLessonVO> queryMyLessonPage(PageQuery pageQuery);

    LearningLessonVO queryMyCurrentLesson();

    void removeLessons(Long userId, List<Long> courseIds);

    void deleteMyLesson(Long user, Long lessonId);

    Long isLessonValid(Long courseId);

    LearningLesson queryByCourseIdAndUserId(Long courseId, Long user);

    void updateLearningPlans(LearningPlanDTO learningPlanDTO);

    LearningPlanPageVO queryLearningPlans(PageQuery query);

    LearningLessonDTO getLesson(Long courseId);
}
