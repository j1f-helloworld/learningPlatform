package com.tianji.learning.service.impl;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.tianji.api.cache.CategoryCache;
import com.tianji.api.client.course.CatalogueClient;
import com.tianji.api.client.course.CourseClient;
import com.tianji.api.client.search.SearchClient;
import com.tianji.api.client.user.UserClient;
import com.tianji.api.dto.course.CataSimpleInfoDTO;
import com.tianji.api.dto.course.CourseFullInfoDTO;
import com.tianji.api.dto.course.CourseSimpleInfoDTO;
import com.tianji.api.dto.user.UserDTO;
import com.tianji.common.domain.dto.PageDTO;
import com.tianji.common.exceptions.BadRequestException;
import com.tianji.common.utils.BeanUtils;
import com.tianji.common.utils.CollUtils;
import com.tianji.common.utils.StringUtils;
import com.tianji.common.utils.UserContext;
import com.tianji.learning.domain.dto.QuestionFormDTO;
import com.tianji.learning.domain.po.InteractionQuestion;
import com.tianji.learning.domain.po.InteractionReply;
import com.tianji.learning.domain.query.QuestionAdminPageQuery;
import com.tianji.learning.domain.vo.QuestionAdminVO;
import com.tianji.learning.domain.vo.QuestionVO;
import com.tianji.learning.enums.QuestionStatus;
import com.tianji.learning.mapper.InteractionQuestionMapper;
import com.tianji.learning.service.IInteractionQuestionService;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.tianji.learning.service.IInteractionReplyService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import com.tianji.learning.domain.query.QuestionPageQuery;

import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

/**
 * <p>
 * 互动提问的问题表 服务实现类
 * </p>
 *
 * @author j1f
 * @since 2026-04-12
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class InteractionQuestionServiceImpl extends ServiceImpl<InteractionQuestionMapper, InteractionQuestion> implements IInteractionQuestionService {
    private final IInteractionReplyService iInteractionReplyService;
    private final UserClient userClient;
    private final SearchClient searchClient;
    private final CourseClient courseClient;
    private final CatalogueClient catalogueClient;
    private final CategoryCache categoryCache;
    @Override
    public void saveQuestion(QuestionFormDTO questionFormDTO) {
        Long userId = UserContext.getUser();
        InteractionQuestion iq = BeanUtils.copyBean(questionFormDTO,InteractionQuestion.class);
        iq.setUserId(userId);
        save(iq);
    }

    @Override
    public PageDTO<QuestionVO> pageQuestion(QuestionPageQuery questionFormDTO) {
        Long courseId = questionFormDTO.getCourseId();
        Long sectionId = questionFormDTO.getSectionId();
        if(courseId == null && sectionId == null){
            throw new BadRequestException("课程id和章节id不能同时为空");
        }
        Page<InteractionQuestion> page = lambdaQuery()
                .select(InteractionQuestion.class,info-> !(info.getProperty().equals("description")))
                .eq(questionFormDTO.getOnlyMine(), InteractionQuestion::getUserId, UserContext.getUser())
                .eq(questionFormDTO.getCourseId() != null, InteractionQuestion::getCourseId, courseId)
                .eq(questionFormDTO.getSectionId() != null, InteractionQuestion::getSectionId, sectionId)
                .eq(InteractionQuestion::getHidden, false)
                .page(questionFormDTO.toMpPageDefaultSortByCreateTimeDesc());
        List<InteractionQuestion> records = page.getRecords();
        if (CollUtils.isEmpty(records)) {
              return PageDTO.empty(page);
        }
        HashSet<Long> ids = new HashSet<>();
        HashSet<Long> answerIds = new HashSet<>();
        for (InteractionQuestion record : records) {
            if(!record.getAnonymity()) {
                ids.add(record.getUserId());
            }
            answerIds.add(record.getLatestAnswerId());
        }
        answerIds.remove(null);
        HashMap<Long, InteractionReply> hashMap =  new HashMap<>(answerIds.size());
        if(CollUtils.isNotEmpty(answerIds)) {
            List<InteractionReply> interactionReplies = iInteractionReplyService.listByIds(answerIds);
            for (InteractionReply interactionReply : interactionReplies) {
                hashMap.put(interactionReply.getId(), interactionReply);
                if(!interactionReply.getAnonymity()) {
                    ids.add(interactionReply.getUserId());
                }
            }
        }
        ids.remove(null);
        Map<Long, UserDTO> collect=new HashMap<>(ids.size());
        if(CollUtils.isNotEmpty(ids)) {
            List<UserDTO> userDTOS = userClient.queryUserByIds(ids);
            collect = userDTOS.stream().collect(Collectors.toMap(UserDTO::getId, u -> u));
        }
        List<QuestionVO> questionVOS = new ArrayList<>(records.size());
        for (InteractionQuestion record : records) {
            QuestionVO questionVO = BeanUtils.copyProperties(record, QuestionVO.class);
            if(!record.getAnonymity()) {
                UserDTO userdto = collect.get(record.getUserId());
                if (userdto != null) {
                    questionVO.setUserIcon(userdto.getIcon());
                    questionVO.setUserName(userdto.getName());
                }
            }
            InteractionReply interactionReply = hashMap.get(record.getLatestAnswerId());
            if(interactionReply!=null) {
                questionVO.setLatestReplyContent(interactionReply.getContent());
                if(!interactionReply.getAnonymity()){
                    UserDTO userDTO = collect.get(interactionReply.getUserId());
                    questionVO.setLatestReplyUser(userDTO.getName());
                }
            }
            questionVOS.add(questionVO);
        }
        return PageDTO.of(page, questionVOS);
    }

    @Override
    public QuestionVO queryQuestionById(Long id) {
        InteractionQuestion interactionQuestion = baseMapper.selectById(id);
        if(interactionQuestion==null||interactionQuestion.getHidden()){
            return null;
        }
        QuestionVO questionVO = BeanUtils.copyBean(interactionQuestion,QuestionVO.class);
        if (!interactionQuestion.getAnonymity()) {
            UserDTO userDTO = userClient.queryUserById(interactionQuestion.getUserId());
            questionVO.setUserIcon(userDTO.getIcon());
            questionVO.setUserName(userDTO.getName());
        }
        return questionVO;
    }

    @Override
    public PageDTO<QuestionAdminVO> pageQuestionAdmin(QuestionAdminPageQuery pageQuery) {
        //处理课程名称
        List<Long> courseIds=null;
        if(StringUtils.isNotEmpty(pageQuery.getCourseName())){
            courseIds = searchClient.queryCoursesIdByName(pageQuery.getCourseName());
            if(CollUtils.isEmpty(courseIds)){
               return PageDTO.empty(0L,0L);
            }
        }
        Integer status = pageQuery.getStatus();
        LocalDateTime beginTime = pageQuery.getBeginTime();
        LocalDateTime endTime = pageQuery.getEndTime();
        Page<InteractionQuestion> page = lambdaQuery()
                .in(courseIds!=null,InteractionQuestion::getCourseId, courseIds)
                .eq(status != null, InteractionQuestion::getStatus, status)
                .gt(beginTime != null, InteractionQuestion::getCreateTime, beginTime)
                .lt(endTime != null, InteractionQuestion::getCreateTime, endTime)
                .page(pageQuery.toMpPageDefaultSortByCreateTimeDesc());
        if(CollUtils.isEmpty(page.getRecords())){
            return PageDTO.empty(page);
        }
        List<InteractionQuestion> records = page.getRecords();
        Set<Long> userIds=new HashSet<>(records.size());
        Set<Long> categoryIds=new HashSet<>(records.size());
        Set<Long> cIds=new HashSet<>(records.size());
        for (InteractionQuestion record : records) {
            userIds.add(record.getUserId());
            categoryIds.add(record.getChapterId());
            categoryIds.add(record.getSectionId());
            cIds.add(record.getCourseId());
        }
        List<UserDTO> userDTOS = userClient.queryUserByIds(userIds);
        Map<Long, UserDTO> collect=new HashMap<>(userDTOS.size());
        if(CollUtils.isNotEmpty(userDTOS)) {
            collect = userDTOS.stream().collect(Collectors.toMap(UserDTO::getId, u -> u));
        }
        List<CourseSimpleInfoDTO> courseSimpleInfoDTOS = courseClient.getSimpleInfoList(cIds);
        Map<Long,CourseSimpleInfoDTO> courseSimpleInfoMap=new HashMap<>(courseSimpleInfoDTOS.size());
        if(CollUtils.isNotEmpty(courseSimpleInfoDTOS)) {
            courseSimpleInfoMap = courseSimpleInfoDTOS.stream().collect(Collectors.toMap(CourseSimpleInfoDTO::getId, u -> u));
        }
        List<CataSimpleInfoDTO> cataSimpleInfoDTOS = catalogueClient.batchQueryCatalogue(categoryIds);
        Map<Long,String> cataSimpleInfoMap=new HashMap<>(cataSimpleInfoDTOS.size());
        if(CollUtils.isNotEmpty(cataSimpleInfoDTOS)) {
            cataSimpleInfoMap = cataSimpleInfoDTOS.stream().collect(Collectors.toMap(CataSimpleInfoDTO::getId, u -> u.getName()));
        }
        List<QuestionAdminVO> questionAdminVOS = new ArrayList<>(records.size());
        for (InteractionQuestion question : records) {
             QuestionAdminVO questionAdminVO = new QuestionAdminVO();
             BeanUtils.copyProperties(question, questionAdminVO);
            UserDTO userDTO = collect.get(question.getUserId());
            if (userDTO != null) {
                questionAdminVO.setUserName(userDTO.getName());
            }
            CourseSimpleInfoDTO courseSimpleInfoDTO = courseSimpleInfoMap.get(question.getCourseId());
            if (courseSimpleInfoDTO != null) {
                questionAdminVO.setCourseName(courseSimpleInfoDTO.getName());
                String categoryNames = categoryCache.getCategoryNames(courseSimpleInfoDTO.getCategoryIds());
                questionAdminVO.setCategoryName(categoryNames);
            }
            questionAdminVO.setChapterName(cataSimpleInfoMap.getOrDefault(question.getChapterId(),""));
            questionAdminVO.setSectionName(cataSimpleInfoMap.getOrDefault(question.getSectionId(),""));
            questionAdminVOS.add(questionAdminVO);
        }
        return PageDTO.of(page, questionAdminVOS);
    }

    @Override
    public QuestionAdminVO getQuestionAdmin(Long id) {
        InteractionQuestion interactionQuestion = baseMapper.selectById(id);
        if (interactionQuestion == null) {
            throw new RuntimeException("问题不存在");
        }
        QuestionAdminVO questionAdminVO = new QuestionAdminVO();
        if (interactionQuestion.getStatus().equals(QuestionStatus.UN_CHECK)) {
            lambdaUpdate().eq(InteractionQuestion::getId, id).set(InteractionQuestion::getStatus, QuestionStatus.CHECKED).update();
        }
        BeanUtils.copyProperties(interactionQuestion, questionAdminVO);
        //提问者信息
        Long userId = interactionQuestion.getUserId();
        UserDTO userDTO = userClient.queryUserById(userId);
        if (userDTO == null) {
            throw new BadRequestException("用户不存在");
        }
        questionAdminVO.setUserName(userDTO.getName());
        questionAdminVO.setUserIcon(userDTO.getIcon());
        //课程信息
        Long courseId = interactionQuestion.getCourseId();
        CourseFullInfoDTO courseInfoById = courseClient.getCourseInfoById(courseId, true, true);
        if (courseInfoById == null) {
            throw new BadRequestException("课程不存在");
        }
        questionAdminVO.setCourseName(courseInfoById.getName());
        questionAdminVO.setCategoryName(categoryCache.getCategoryNames(courseInfoById.getCategoryIds()));
        //老师名称
        List<Long> teacherIds = courseInfoById.getTeacherIds();
        if (CollUtils.isNotEmpty(teacherIds)) {
            StringBuilder stringBuilder = new StringBuilder();
            userClient.queryUserByIds(teacherIds).forEach(userDto->
            {
                stringBuilder.append(userDto.getName()).append(" ");
            });
            questionAdminVO.setTeacherName(stringBuilder.toString());
        }
        return questionAdminVO;
    }
}
