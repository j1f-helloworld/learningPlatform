package com.tianji.learning.service.impl;

import com.tianji.api.client.course.CourseClient;
import com.tianji.api.dto.course.CourseFullInfoDTO;
import com.tianji.api.dto.leanring.LearningLessonDTO;
import com.tianji.api.dto.leanring.LearningRecordDTO;
import com.tianji.common.utils.BeanUtils;
import com.tianji.common.utils.UserContext;
import com.tianji.learning.Utils.LearningRecordTask;
import com.tianji.learning.domain.dto.LearningPlanDTO;
import com.tianji.learning.domain.dto.LearningRecordFormDTO;
import com.tianji.learning.domain.po.LearningLesson;
import com.tianji.learning.domain.po.LearningRecord;
import com.tianji.learning.enums.LessonStatus;
import com.tianji.learning.enums.PlanStatus;
import com.tianji.learning.enums.SectionType;
import com.tianji.learning.mapper.LearningRecordMapper;
import com.tianji.learning.service.ILearningLessonService;
import com.tianji.learning.service.ILearningRecordService;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * <p>
 * 学习记录表 服务实现类
 * </p>
 *
 * @author j1f
 * @since 2026-04-11
 */
@Service
@RequiredArgsConstructor
public class LearningRecordServiceImpl extends ServiceImpl<LearningRecordMapper, LearningRecord> implements ILearningRecordService {
    private final LearningRecordMapper learningRecordMapper;
    private final ILearningLessonService learningLessonService;
    private final CourseClient courseClient;
    private final LearningRecordTask learningRecordTask;
    @Override
    public LearningLessonDTO queryLearningRecordByCourse(Long courseId) {
        //登录用户
        Long user = UserContext.getUser();
        //查询课表
        LearningLesson lesson = learningLessonService.queryByCourseIdAndUserId(courseId,user);
        if (lesson == null) {
            return null;
        }
        //查询学习记录
        List<LearningRecord> list = lambdaQuery()
                .eq(LearningRecord::getLessonId, lesson.getId())
                .list();
        LearningLessonDTO dto = new LearningLessonDTO();
        dto.setId(lesson.getId());
        dto.setLatestSectionId(lesson.getLatestSectionId());
        dto.setRecords(BeanUtils.copyList(list, LearningRecordDTO.class));
        return dto;
    }

    @Override
    @Transactional
    public void addLearningRecord(LearningRecordFormDTO learningRecordFormDTO) {
        Long userId = UserContext.getUser();
        if(learningRecordFormDTO == null){
             throw new RuntimeException("学习记录不能为空");
         }
        boolean finished = false;
        if (learningRecordFormDTO.getSectionType()== SectionType.VIDEO) {
            //处理视频
            finished = handleVideo(userId,learningRecordFormDTO);
        }else{
            //处理考试
            finished = handleExam(userId,learningRecordFormDTO);
        }
        if(!finished){
            return;
        }
        //处理课表
        handleLesson(userId,learningRecordFormDTO);
    }



    private void handleLesson(Long userId, LearningRecordFormDTO learningRecordFormDTO) {
        LearningLesson lesson = learningLessonService.getById(learningRecordFormDTO.getLessonId());
        if(lesson == null){
            throw new RuntimeException("课程不存在");
        }
        boolean finishedAll = false;

            CourseFullInfoDTO courseInfoById = courseClient.getCourseInfoById(lesson.getCourseId(), false, false);
            if(courseInfoById== null){
                throw new RuntimeException("课程不存在");
            }
            if (lesson.getLearnedSections()+1>=courseInfoById.getSectionNum()) {
                     finishedAll = true;
            }
        learningLessonService.lambdaUpdate()
                .eq(LearningLesson::getId,learningRecordFormDTO.getLessonId())
                .set(lesson.getLearnedSections()==0,LearningLesson::getStatus,LessonStatus.LEARNING.getValue())
                .set(finishedAll, LearningLesson::getStatus, LessonStatus.FINISHED.getValue())
                .set(LearningLesson::getLearnedSections,lesson.getLearnedSections()+1)
                .update();
    }

    private boolean handleVideo(Long userId, LearningRecordFormDTO learningRecordFormDTO) {
        //查询记录是否存在
        LearningRecord one = queryOldRecord(learningRecordFormDTO.getLessonId(),learningRecordFormDTO.getSectionId());
        if (one == null) {
            //新增
            LearningRecord bean = BeanUtils.toBean(learningRecordFormDTO, LearningRecord.class);
            bean.setUserId(userId);
            boolean save = save(bean);
            if(!save){
                throw new RuntimeException("保存学习记录失败");
            }
            return false;
        } else {
            if(learningRecordFormDTO.getMoment()==null){
                log.error("学习记录参数错误，moment为空");
                learningRecordFormDTO.setMoment(0);
            }
            //更新
            boolean finished=(!one.getFinished())&& (learningRecordFormDTO.getMoment()*2>=learningRecordFormDTO.getDuration());
            if(!finished){
                LearningRecord learningRecord = new LearningRecord();
                learningRecord.setId(one.getId());
                learningRecord.setMoment(learningRecordFormDTO.getMoment());
                learningRecord.setLessonId(learningRecordFormDTO.getLessonId());
                learningRecord.setSectionId(learningRecordFormDTO.getSectionId());
                learningRecord.setFinished(one.getFinished());
                learningRecordTask.addLearningRecord(learningRecord);
                return false;
            }
            boolean success=lambdaUpdate()
                    .set(LearningRecord::getFinished,true)
                    .set(LearningRecord::getMoment,learningRecordFormDTO.getMoment())
                    .eq(LearningRecord::getId,one.getId())
                    .set(LearningRecord::getFinishTime,learningRecordFormDTO.getCommitTime())
                    .update();
            if(!success){
                log.error("更新学习记录失败");
            }
            learningRecordTask.deleteData(learningRecordFormDTO.getLessonId(),learningRecordFormDTO.getSectionId());
            return true;
        }
    }

    private LearningRecord queryOldRecord(Long lessonId, Long sectionId) {
        LearningRecord learningRecord = learningRecordTask.queryData(lessonId, sectionId);
        if (learningRecord != null) {
                return learningRecord;
        }
        learningRecord = lambdaQuery()
                .eq(LearningRecord::getLessonId, lessonId)
                .eq(LearningRecord::getSectionId, sectionId)
                .one();
        learningRecordTask.addLearningRecord(learningRecord);
        return learningRecord;
    }

    private boolean handleExam(Long userId, LearningRecordFormDTO learningRecordFormDTO) {
        LearningRecord bean = BeanUtils.toBean(learningRecordFormDTO, LearningRecord.class);
        bean.setUserId(userId);
        bean.setFinished(true);
        bean.setFinishTime(learningRecordFormDTO.getCommitTime());
        boolean save = save(bean);
        if (!save) {
            throw new RuntimeException("保存学习记录失败");
        }
        return true;
    }
}
