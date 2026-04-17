package com.tianji.remark.task;

import com.tianji.remark.service.ILikedRecordService;
import lombok.RequiredArgsConstructor;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
@RequiredArgsConstructor
public class LikedTimesCheckTask {
    private static final List<String> bizTypes= List.of("QA","NOTE");
    private static final Long times=30L;
    private final ILikedRecordService likedRecordService;
    @Scheduled(fixedDelay = 60000)
    public void checkLikedTimes(){
        for (String bizType : bizTypes) {
            likedRecordService.checkLikedTimes(bizType, times);
        }
    }
}
