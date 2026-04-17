package com.tianji.learning.service.impl;

import cn.hutool.core.io.unit.DataUnit;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.tianji.api.client.course.CatalogueClient;
import com.tianji.api.client.course.CourseClient;
import com.tianji.api.dto.IdAndNumDTO;
import com.tianji.api.dto.course.CataSimpleInfoDTO;
import com.tianji.api.dto.course.CourseFullInfoDTO;
import com.tianji.api.dto.course.CourseSimpleInfoDTO;
import com.tianji.api.dto.leanring.LearningLessonDTO;
import com.tianji.common.domain.dto.PageDTO;
import com.tianji.common.domain.query.PageQuery;
import com.tianji.common.exceptions.BadRequestException;
import com.tianji.common.utils.BeanUtils;
import com.tianji.common.utils.CollUtils;
import com.tianji.common.utils.DateUtils;
import com.tianji.common.utils.UserContext;
import com.tianji.learning.domain.dto.LearningPlanDTO;
import com.tianji.learning.domain.po.LearningLesson;
import com.tianji.learning.domain.po.LearningRecord;
import com.tianji.learning.domain.vo.LearningLessonVO;
import com.tianji.learning.domain.vo.LearningPlanPageVO;
import com.tianji.learning.domain.vo.LearningPlanVO;
import com.tianji.learning.enums.LessonStatus;
import com.tianji.learning.enums.PlanStatus;
import com.tianji.learning.mapper.LearningLessonMapper;
import com.tianji.learning.mapper.LearningRecordMapper;
import com.tianji.learning.service.ILearningLessonService;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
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
    private final LearningRecordMapper learningRecordMapper;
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
        Map<Long, CourseSimpleInfoDTO> collect = getLongCourseSimpleInfoDTOMap(records);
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

    private Map<Long, CourseSimpleInfoDTO> getLongCourseSimpleInfoDTOMap(List<LearningLesson> records) {
        Set<Long> courseIds = records.stream().map(LearningLesson::getCourseId).collect(Collectors.toSet());
        List<CourseSimpleInfoDTO> simpleInfos = courseClient.getSimpleInfoList(courseIds);
        if(CollUtils.isEmpty(simpleInfos)){
            throw new BadRequestException("课程不存在");
        }
        Map<Long, CourseSimpleInfoDTO> collect = simpleInfos.stream().collect(Collectors.toMap(CourseSimpleInfoDTO::getId, c -> c));
        return collect;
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

    @Override
    public LearningLesson queryByCourseIdAndUserId(Long courseId, Long user) {
        return getOne(new LambdaQueryWrapper<LearningLesson>().eq(LearningLesson::getCourseId, courseId).eq(LearningLesson::getUserId, user));
    }

    @Override
    public void updateLearningPlans(LearningPlanDTO learningPlanDTO) {
        //查询指定课表数据
        LearningLesson lesson = this.queryByCourseIdAndUserId(learningPlanDTO.getCourseId(), UserContext.getUser());
        if (lesson == null) {
            throw new RuntimeException("课程不存在");
        }
        //更新学习计划
        LearningLesson lesson1 = new LearningLesson();
        lesson1.setId(lesson.getId());
        lesson1.setWeekFreq(learningPlanDTO.getFreq());
        if(lesson.getPlanStatus()==PlanStatus.NO_PLAN.getValue()) {
            lesson1.setPlanStatus(PlanStatus.PLAN_RUNNING.getValue());
        }
        updateById(lesson1);
    }

    @Override
    public LearningPlanPageVO queryLearningPlans(PageQuery query) {
        LearningPlanPageVO result = new LearningPlanPageVO();
        //用户对象
        Long userId = UserContext.getUser();
        //起始时间
        LocalDate now = LocalDate.now();
        LocalDateTime beginTime = DateUtils.getWeekBeginTime(now);
        LocalDateTime endTime = DateUtils.getWeekEndTime(now);
        //总的数据
        Integer i = learningRecordMapper.selectCount(new LambdaQueryWrapper<LearningRecord>().eq(LearningRecord::getUserId, userId)
                .eq(LearningRecord::getFinished, true)
                .gt(LearningRecord::getFinishTime, beginTime)
                .le(LearningRecord::getFinishTime, endTime));
        Integer sum=getBaseMapper().querySumOfFreq(userId);
        result.setWeekTotalPlan(sum);
        result.setWeekFinished(i);
        //分页数据
        Page<LearningLesson> latestLearnTime = lambdaQuery().eq(LearningLesson::getUserId, userId)
                .eq(LearningLesson::getPlanStatus, PlanStatus.PLAN_RUNNING)
                .in(LearningLesson::getStatus, LessonStatus.NOT_BEGIN, LessonStatus.LEARNING)
                .page(query.toMpPage("latest_learn_time", false));
        List<LearningLesson> records = latestLearnTime.getRecords();
        if(CollUtils.isEmpty(latestLearnTime.getRecords())){
           result.setTotal(Long.valueOf(query.getPageNo()));
           result.setPages(Long.valueOf(query.getPageSize()));
           return result;
        }
        Map<Long, CourseSimpleInfoDTO> longCourseSimpleInfoDTOMap = getLongCourseSimpleInfoDTOMap(latestLearnTime.getRecords());
        List<IdAndNumDTO> list=learningRecordMapper.countLearnedSections(userId,beginTime,endTime);
        Map<Long, Integer> map = IdAndNumDTO.toMap(list);
        List<LearningPlanVO> learningPlanVos=new ArrayList<>(records.size());
        for (LearningLesson record : records) {
            LearningPlanVO learningPlanVO = BeanUtils.copyBean(record, LearningPlanVO.class);
            CourseSimpleInfoDTO courseSimpleInfoDTO = longCourseSimpleInfoDTOMap.get(record.getCourseId());
            if (courseSimpleInfoDTO != null) {
                learningPlanVO.setCourseName(courseSimpleInfoDTO.getName());
                learningPlanVO.setSections(courseSimpleInfoDTO.getSectionNum());
            }
            Integer orDefault = map.getOrDefault(record.getId(), 0);
            learningPlanVO.setWeekLearnedSections(orDefault);
            learningPlanVos.add(learningPlanVO);
        }
        return result.pageInfo(latestLearnTime.getTotal(),latestLearnTime.getPages(),learningPlanVos);
    }

    @Override
    public LearningLessonDTO getLesson(Long courseId) {
        if(courseId==null){
            return null;
        }
        LearningLesson lesson = this.lambdaQuery()
                .eq(LearningLesson::getCourseId, courseId)
                .eq(LearningLesson::getUserId,UserContext.getUser())
                .one();
        return BeanUtils.copyBean(lesson, LearningLessonDTO.class);

    }
}
