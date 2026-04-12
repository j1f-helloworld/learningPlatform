package com.tianji.learning.controller;


import com.tianji.api.dto.leanring.LearningLessonDTO;
import com.tianji.learning.domain.dto.LearningPlanDTO;
import com.tianji.learning.domain.dto.LearningRecordFormDTO;
import com.tianji.learning.service.ILearningLessonService;
import com.tianji.learning.service.ILearningRecordService;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

/**
 * <p>
 * 学习记录表 前端控制器
 * </p>
 *
 * @author j1f
 * @since 2026-04-11
 */
@RestController
@RequestMapping("/learning-records")
@Api(tags = "学习记录相关接口")
@RequiredArgsConstructor
public class LearningRecordController {
    private final ILearningRecordService learningRecordService;
    @GetMapping("/course/{courseId}")
    @ApiOperation(value = "根据课程id查询学习记录")
    public LearningLessonDTO queryLearningRecordByCourse(@PathVariable("courseId") Long courseId){
           return learningRecordService.queryLearningRecordByCourse(courseId);
    }
    @PostMapping
    @ApiOperation(value = "添加学习记录")
    public void addLearningRecord(@RequestBody LearningRecordFormDTO learningRecordFormDTO){
            learningRecordService.addLearningRecord(learningRecordFormDTO);
    }

}
