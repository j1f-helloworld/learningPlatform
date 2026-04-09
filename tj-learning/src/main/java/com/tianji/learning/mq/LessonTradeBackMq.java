package com.tianji.learning.mq;

import com.tianji.api.dto.trade.OrderBasicDTO;
import com.tianji.common.constants.MqConstants;
import com.tianji.common.utils.CollUtils;
import com.tianji.learning.service.ILearningLessonService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.annotation.Exchange;
import org.springframework.amqp.rabbit.annotation.Queue;
import org.springframework.amqp.rabbit.annotation.QueueBinding;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
@Slf4j
public class LessonTradeBackMq {
    private final ILearningLessonService iLearningLessonService;
    @RabbitListener(bindings =@QueueBinding(
            value = @Queue(value = "learning.lesson.back.mq",durable = "true"),
            exchange = @Exchange(value = MqConstants.Exchange.ORDER_EXCHANGE,type ="topic"),
            key = MqConstants.Key.ORDER_REFUND_KEY
    ))
     void TradeBack(OrderBasicDTO orderBasicDTO) {
        try {
            log.info("订单退款消息：{}", orderBasicDTO);
            if (orderBasicDTO == null || CollUtils.isEmpty(orderBasicDTO.getCourseIds()) || orderBasicDTO.getOrderId() == null) {
                log.error("订单退款消息为空：{}", orderBasicDTO);
                return;
            }
            //退款课程
            iLearningLessonService.removeLessons(orderBasicDTO.getUserId(),orderBasicDTO.getCourseIds());
            return;
        }catch (Exception e){
            log.error("订单退款消息处理异常：{}", orderBasicDTO,e);
        }

    }
}
