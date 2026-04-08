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

@Slf4j
@Component
@RequiredArgsConstructor
public class LessonChangeListener {

    private final ILearningLessonService iLearningLessonService;
    @RabbitListener(bindings = @QueueBinding(
            value = @Queue(value = "learning.lesson.pay.mq",durable = "true"),
            exchange = @Exchange(name=MqConstants.Exchange.ORDER_EXCHANGE,type="topic"),
            key = MqConstants.Key.ORDER_PAY_KEY
    ))
    void lessonChanged(OrderBasicDTO orderBasicDTO) {
        try{
        if(orderBasicDTO==null|| CollUtils.isEmpty(orderBasicDTO.getCourseIds())||orderBasicDTO.getUserId()==null){
                 log.error("订单信息不完整");
                 return;
        }
        log.debug("用户{}，订单{}，购买课程{}",orderBasicDTO.getUserId(),orderBasicDTO.getOrderId(),orderBasicDTO.getCourseIds());
        //添加课程
        iLearningLessonService.addLesson(orderBasicDTO.getUserId(),orderBasicDTO.getCourseIds());
        }catch (Exception e){
            log.error("课程添加失败",e);
        }
    }
}
