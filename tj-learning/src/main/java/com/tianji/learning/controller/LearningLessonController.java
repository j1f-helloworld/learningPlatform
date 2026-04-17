package com.tianji.learning.controller;

import com.tianji.api.dto.leanring.LearningLessonDTO;
import com.tianji.common.domain.dto.PageDTO;
import com.tianji.common.domain.query.PageQuery;
import com.tianji.common.utils.UserContext;
import com.tianji.learning.domain.dto.LearningPlanDTO;
import com.tianji.learning.domain.vo.LearningLessonVO;
import com.tianji.learning.domain.vo.LearningPlanPageVO;
import com.tianji.learning.service.ILearningLessonService;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

/**
 * <p>
 * 学生课程表 前端控制器
 * </p>
 *
 * @author j1f
 * @since 2026-04-08
 */
@RestController
@RequestMapping("/lessons")
@Api( tags = "我的课表相关接口")
@RequiredArgsConstructor
public class LearningLessonController {
        private final ILearningLessonService learningLessonService;
        @GetMapping("/page")
        @ApiOperation("分页查询我的课程表")
        public PageDTO<LearningLessonVO> queryMyLessonPage(PageQuery pageQuery){
             return learningLessonService.queryMyLessonPage(pageQuery);
        }
        @GetMapping("/now")
        @ApiOperation("查询正在学习的课程")
        public LearningLessonVO queryMyCurrentLesson() {
                return learningLessonService.queryMyCurrentLesson();
        }
        @DeleteMapping
        @ApiOperation("删除我的课程表")
        public void deleteMyLesson(@RequestParam Long lessonId) {
                Long user = UserContext.getUser();
                learningLessonService.deleteMyLesson(user, lessonId);
        }
        @GetMapping("/{courseId}/valid")
        @ApiOperation(value = "查询课程是否有效",response = Long.class)
        public Long isLessonValid(@PathVariable("courseId") Long courseId){
                return learningLessonService.isLessonValid(courseId);
        }
        @PostMapping("/plans")
        @ApiOperation(value = "更新学习计划")
        public void updateFrequency(@RequestBody LearningPlanDTO learningPlanDTO){
                learningLessonService.updateLearningPlans(learningPlanDTO);
        }
        @GetMapping("/plans")
        @ApiOperation(value = "查询学习计划")
        public LearningPlanPageVO queryLearningPlans(PageQuery query){
                return learningLessonService.queryLearningPlans(query);
        }
        @GetMapping("/{courseId}")
        public LearningLessonDTO getLesson(@PathVariable("courseId") Long courseId){
                return learningLessonService.getLesson(courseId);
        }
}
