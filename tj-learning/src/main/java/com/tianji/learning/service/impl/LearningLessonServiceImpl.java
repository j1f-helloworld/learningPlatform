package com.tianji.learning.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.tianji.api.client.course.CatalogueClient;
import com.tianji.api.client.course.CourseClient;
import com.tianji.api.dto.course.CataSimpleInfoDTO;
import com.tianji.api.dto.course.CourseFullInfoDTO;
import com.tianji.api.dto.course.CourseSimpleInfoDTO;
import com.tianji.common.domain.dto.PageDTO;
import com.tianji.common.domain.query.PageQuery;
import com.tianji.common.exceptions.BadRequestException;
import com.tianji.common.utils.BeanUtils;
import com.tianji.common.utils.CollUtils;
import com.tianji.common.utils.UserContext;
import com.tianji.learning.domain.po.LearningLesson;
import com.tianji.learning.domain.vo.LearningLessonVO;
import com.tianji.learning.enums.LessonStatus;
import com.tianji.learning.mapper.LearningLessonMapper;
import com.tianji.learning.service.ILearningLessonService;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * <p>
 * 学生课程表 服务实现类
 * </p>
 *
 * @author j1f
 * @since 2026-04-08
 */
@Service
@RequiredArgsConstructor
@Slf4j
@Transactional
public class LearningLessonServiceImpl extends ServiceImpl<LearningLessonMapper, LearningLesson> implements ILearningLessonService {
    private final CourseClient courseClient;
    private final CatalogueClient catalogueClient;
    private final LearningLessonMapper learningLessonMapper;
    @Override
    public void addLesson(Long userId, List<Long> courseIds) {
          //查询有效期
        List<CourseSimpleInfoDTO> simpleInfoList = courseClient.getSimpleInfoList(courseIds);
        if(CollUtils.isEmpty(simpleInfoList)){
            log.error("课程不存在");
            return;
        }
        List<LearningLesson> arrayList = new ArrayList<>(simpleInfoList.size());
        for (CourseSimpleInfoDTO simpleInfo : simpleInfoList) {
            LearningLesson lesson = new LearningLesson();
            Integer validDuration = simpleInfo.getValidDuration();
            if(validDuration!=null&&validDuration>0){
                lesson.setCreateTime(LocalDateTime.now());
                lesson.setExpireTime(LocalDateTime.now().plusMonths(validDuration));
            }
            lesson.setUserId(userId);
            lesson.setCourseId(simpleInfo.getId());
            arrayList.add(lesson);
        }
        //添加课程
        saveBatch(arrayList);
    }

    @Override
    public PageDTO<LearningLessonVO> queryMyLessonPage(PageQuery pageQuery) {
        Long user = UserContext.getUser();
        Page<LearningLesson> latestLearnTime = lambdaQuery()
                .eq(LearningLesson::getUserId, user)
                .page(pageQuery.toMpPage("latest_learn_time", false));
        List<LearningLesson> records = latestLearnTime.getRecords();
        if(CollUtils.isEmpty(records)){
              return PageDTO.empty(latestLearnTime);
        }
        Set<Long> courseIds = records.stream().map(LearningLesson::getCourseId).collect(Collectors.toSet());
        List<CourseSimpleInfoDTO> simpleInfos = courseClient.getSimpleInfoList(courseIds);
        if(CollUtils.isEmpty(simpleInfos)){
            throw new BadRequestException("课程不存在");
        }
        Map<Long, CourseSimpleInfoDTO> collect = simpleInfos.stream().collect(Collectors.toMap(CourseSimpleInfoDTO::getId, c -> c));
        List<LearningLessonVO> lessons= new ArrayList<>(records.size());
        for (LearningLesson record : records) {
            LearningLessonVO lesson = new LearningLessonVO();
            BeanUtils.copyProperties(record, lesson);
            CourseSimpleInfoDTO courseSimpleInfoDTO = collect.get(record.getCourseId());
            if(courseSimpleInfoDTO==null){
                throw new BadRequestException("课程不存在aaaa");
            }
            lesson.setCourseName(courseSimpleInfoDTO.getName());
            lesson.setCourseCoverUrl(courseSimpleInfoDTO.getCoverUrl());
            lesson.setSections(courseSimpleInfoDTO.getSectionNum());
            lessons.add(lesson);
        }
        return PageDTO.of(latestLearnTime,lessons);
    }

    @Override
    public LearningLessonVO queryMyCurrentLesson() {
        Long user = UserContext.getUser();
        LearningLesson one = lambdaQuery().eq(LearningLesson::getUserId, user)
                .eq(LearningLesson::getStatus, LessonStatus.LEARNING)
                .orderByDesc(LearningLesson::getLatestLearnTime)
                .last("limit 1")
                .one();
        if(one==null) {
            return null;
        }
        LearningLessonVO lessonVO= BeanUtils.copyBean(one, LearningLessonVO.class);
        CourseFullInfoDTO infoDto = courseClient.getCourseInfoById(one.getCourseId(), false, false);
        if(infoDto==null){
            throw new BadRequestException("课程不存在");
        }
        lessonVO.setCourseName(infoDto.getName());
        lessonVO.setCourseCoverUrl(infoDto.getCoverUrl());
        lessonVO.setSections(infoDto.getSectionNum());
        Integer courseAmount = lambdaQuery()
                .eq(LearningLesson::getUserId,user)
                .count();
        lessonVO.setCourseAmount(courseAmount);
        List<CataSimpleInfoDTO> cataInfos =
                catalogueClient.batchQueryCatalogue(CollUtils.singletonList(one.getLatestSectionId()));
        if(CollUtils.isNotEmpty(cataInfos)){
            CataSimpleInfoDTO cataInfo = cataInfos.get(0);
            lessonVO.setLatestSectionName(cataInfo.getName());
            lessonVO.setLatestSectionIndex(cataInfo.getCIndex());
        }
        return lessonVO;
    }
    @Override
    public void removeLessons(Long userId, List<Long> courseIds) {
        //删除用户对应课程集合
        LambdaQueryWrapper<LearningLesson> objectLambdaQueryWrapper = new LambdaQueryWrapper<>();
        objectLambdaQueryWrapper.eq(LearningLesson::getUserId,userId);
        objectLambdaQueryWrapper.in(LearningLesson::getCourseId,courseIds);
        learningLessonMapper.delete(objectLambdaQueryWrapper);
    }

    @Override
    public void deleteMyLesson(Long user, Long lessonId) {
        LambdaQueryWrapper<LearningLesson> objectLambdaQueryWrapper = new LambdaQueryWrapper<>();
        objectLambdaQueryWrapper.eq(LearningLesson::getUserId,user);
        objectLambdaQueryWrapper.eq(LearningLesson::getCourseId,lessonId);
        learningLessonMapper.delete(objectLambdaQueryWrapper);
    }

    @Override
    public Long isLessonValid(Long courseId) {
        if(courseId==null){
            log.error("课程id为空");
            return null;
        }
        Long user = UserContext.getUser();
        LearningLesson one = lambdaQuery().eq(LearningLesson::getUserId, user).eq(LearningLesson::getCourseId, courseId).one();
        if(one==null||one.getExpireTime().isBefore(LocalDateTime.now())){
            return null;
        }
        return one.getCourseId();
    }
}
