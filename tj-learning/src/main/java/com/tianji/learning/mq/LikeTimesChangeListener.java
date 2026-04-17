package com.tianji.learning.mq;

import com.tianji.api.dto.remark.LikeTimesDTO;
import com.tianji.learning.domain.po.InteractionReply;
import com.tianji.learning.service.IInteractionReplyService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.core.ExchangeTypes;
import org.springframework.amqp.rabbit.annotation.Exchange;
import org.springframework.amqp.rabbit.annotation.Queue;
import org.springframework.amqp.rabbit.annotation.QueueBinding;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

import static com.tianji.common.constants.MqConstants.Exchange.LIKE_RECORD_EXCHANGE;
import static com.tianji.common.constants.MqConstants.Key.QA_LIKED_TIMES_KEY;
@Slf4j
@Component
@RequiredArgsConstructor
public class LikeTimesChangeListener {
    private final IInteractionReplyService interactionReplyService;
    @RabbitListener(bindings = @QueueBinding(
            value = @Queue(value = "qa.liked.times.queue", durable = "true"),
            exchange = @Exchange(name = LIKE_RECORD_EXCHANGE,type = ExchangeTypes.TOPIC),
            key = QA_LIKED_TIMES_KEY
    ))
    public void listenReplyLikedTimesChanged(List<LikeTimesDTO> likeTimesDTOs){
        log.debug("收到点赞数变更消息:{}", likeTimesDTOs);
        try {
            List<InteractionReply> list=new ArrayList<>(likeTimesDTOs.size());
            for (LikeTimesDTO likeTimesDTO : likeTimesDTOs) {
                InteractionReply interactionReply = new InteractionReply();
                interactionReply.setId(likeTimesDTO.getBizId());
                interactionReply.setLikedTimes(likeTimesDTO.getLikeTimes());
                list.add(interactionReply);
            }
            interactionReplyService.updateBatchById(list);
        }catch (Exception e){
            log.error("处理点赞数变更消息异常", e);
        }
    }
}
