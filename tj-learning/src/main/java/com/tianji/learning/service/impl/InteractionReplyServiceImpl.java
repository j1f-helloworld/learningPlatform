package com.tianji.learning.service.impl;

import cn.hutool.core.util.IdUtil;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.tianji.api.client.remark.RemarkClient;
import com.tianji.api.client.user.UserClient;
import com.tianji.api.dto.user.UserDTO;
import com.tianji.common.domain.dto.PageDTO;
import com.tianji.common.exceptions.BadRequestException;
import com.tianji.common.utils.BeanUtils;
import com.tianji.common.utils.CollUtils;
import com.tianji.common.utils.UserContext;
import com.tianji.learning.domain.dto.ReplyDTO;
import com.tianji.learning.domain.po.InteractionReply;
import com.tianji.learning.domain.query.ReplyPageQuery;
import com.tianji.learning.domain.vo.ReplyVO;
import com.tianji.learning.mapper.InteractionQuestionMapper;
import com.tianji.learning.mapper.InteractionReplyMapper;
import com.tianji.learning.service.IInteractionReplyService;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * <p>
 * 互动问题的回答或评论 服务实现类
 * </p>
 *
 * @author j1f
 * @since 2026-04-12
 */
@Service
@RequiredArgsConstructor
public class InteractionReplyServiceImpl extends ServiceImpl<InteractionReplyMapper, InteractionReply> implements IInteractionReplyService {
    private final InteractionQuestionMapper interactionQuestionMapper;
    private final UserClient userClient;
    private final RemarkClient remarkClient;

    @Override
    public void addReply(ReplyDTO replyDTO) {
        if (replyDTO == null) {
            throw new RuntimeException("回复不能为空");
        }
        InteractionReply interactionReply = new InteractionReply();
        interactionReply.setId(IdUtil.getSnowflake().nextId());
        BeanUtils.copyProperties(replyDTO, interactionReply);
        interactionReply.setUserId(UserContext.getUser());
        interactionReply.setQuestionId(replyDTO.getQuestionId());
        save(interactionReply);
        if (replyDTO.getAnswerId() == null) {
            Long questionId = replyDTO.getQuestionId();
            interactionQuestionMapper.updateLatestReplyIdAndPlusOne(questionId, interactionReply.getId());
        }else{
            Long answerId = replyDTO.getAnswerId();
            lambdaUpdate()
                    .eq(InteractionReply::getId, answerId)
                    .setSql("reply_times = reply_times + 1")  // 核心：自增1
                    .update();
        }
        if(replyDTO.getIsStudent()){
            Long questionId = replyDTO.getQuestionId();
            interactionQuestionMapper.updateStatue(questionId);
        }
    }

    @Override
    public PageDTO<ReplyVO> getReplyPage(ReplyPageQuery query,Boolean isAdmin) {
        return getReplyVOPageDTO(query, isAdmin);
    }

    @Override
    public void updateHidden(Long id, Boolean hidden) {
        InteractionReply interactionReply = baseMapper.selectById(id);
        if(interactionReply == null){
            throw new BadRequestException("参数错误");
        }
        InteractionReply ip = lambdaQuery().eq(InteractionReply::getId, id)
                .one();
        if(ip==null){
            throw new BadRequestException("参数错误");
        }
        lambdaUpdate()
                .eq(InteractionReply::getId,ip.getId())
                .set(InteractionReply::getHidden, hidden)
                .update();
        
    }

    private PageDTO<ReplyVO> getReplyVOPageDTO(ReplyPageQuery query, Boolean isAdmin) {
        if(query == null||(query.getQuestionId() == null && query.getAnswerId() == null)){
            throw new RuntimeException("参数错误");
        }
        Page<InteractionReply> queryPo = lambdaQuery()
                .eq(query.getQuestionId() != null, InteractionReply::getQuestionId, query.getQuestionId())
                .eq(query.getAnswerId() != null, InteractionReply::getAnswerId, query.getAnswerId())
                .eq(!isAdmin, InteractionReply::getHidden,false)
                .page(query.toMpPage("liked_times", false));
        List<InteractionReply> records = queryPo.getRecords();
        if(CollUtils.isEmpty(records)){
            return PageDTO.empty(query.toMpPageDefaultSortByCreateTimeDesc());
        }
        List<ReplyVO> replyVOS = new ArrayList<>(records.size());
        List<Long> collectIdSet=records.stream().map(InteractionReply::getUserId).collect(Collectors.toList());
        List<UserDTO> userDTOS = userClient.queryUserByIds(collectIdSet);
        if (CollUtils.isEmpty(userDTOS)) {
            log.debug("w6666");
            return PageDTO.empty(query.toMpPageDefaultSortByCreateTimeDesc());
        }
        Map<Long, UserDTO> collect = userDTOS.stream().collect(Collectors.toMap(UserDTO::getId, c -> c));
        Map<Long,UserDTO> targetMap=null;
        if(query.getAnswerId()!=null){
            List<Long> targeList = records.stream().map(InteractionReply::getAnswerId).collect(Collectors.toList());
            List<InteractionReply> list = lambdaQuery()
                    .in(InteractionReply::getId, targeList).list();
            List<Long> collect1 = list.stream().map(InteractionReply::getUserId).collect(Collectors.toList());
            List<UserDTO> userDTOS1 = userClient.queryUserByIds(collect1);
            if (CollUtils.isEmpty(userDTOS1)) {
                return PageDTO.empty(query.toMpPageDefaultSortByCreateTimeDesc());
            }
            targetMap = userDTOS1.stream().collect(Collectors.toMap(UserDTO::getId, c -> c));
        }
        Set<Long> likeRecordList = remarkClient.getLikeRecordList(records.stream().map(InteractionReply::getId).collect(Collectors.toList()));
        for (InteractionReply record : records) {
            ReplyVO replyVO = new ReplyVO();
            BeanUtils.copyProperties(record, replyVO);
            UserDTO userDTO = collect.get(record.getUserId());
            if (userDTO != null) {
                replyVO.setUserName(userDTO.getName());
                replyVO.setUserIcon(userDTO.getIcon());
                replyVO.setUserId(userDTO.getId());
                replyVO.setAnonymity(record.getAnonymity());
            }
            if(!isAdmin&&record.getAnonymity()){
                replyVO.setUserName(null);
                replyVO.setUserIcon(null);
            }
            if(query.getAnswerId()!=null) {
                if(CollUtils.isEmpty(targetMap)){
                    return PageDTO.empty(query.toMpPageDefaultSortByCreateTimeDesc());
                }
               replyVO.setTargetUserName(targetMap.get(record.getTargetUserId()).getName());
               replyVO.setReplyTimes(null);
            }
            if(likeRecordList.contains(record.getId())){
                replyVO.setLiked(true);
            }
            replyVOS.add(replyVO);
        }
        return PageDTO.of(queryPo, replyVOS);
    }
}
