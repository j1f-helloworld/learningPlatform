package com.tianji.learning.service.impl;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.tianji.api.client.course.CourseClient;
import com.tianji.api.dto.course.CourseSimpleInfoDTO;
import com.tianji.common.domain.dto.PageDTO;
import com.tianji.common.domain.query.PageQuery;
import com.tianji.common.exceptions.BadRequestException;
import com.tianji.common.utils.BeanUtils;
import com.tianji.common.utils.CollUtils;
import com.tianji.common.utils.UserContext;
import com.tianji.learning.domain.po.LearningLesson;
import com.tianji.learning.domain.vo.LearningLessonVO;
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
}
