package com.tianji.learning.Utils;

import com.tianji.common.utils.JsonUtils;
import com.tianji.common.utils.StringUtils;
import com.tianji.learning.domain.po.LearningLesson;
import com.tianji.learning.domain.po.LearningRecord;
import com.tianji.learning.mapper.LearningRecordMapper;
import com.tianji.learning.service.ILearningLessonService;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import javax.annotation.PostConstruct;
import javax.annotation.PreDestroy;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.DelayQueue;

@Component
@RequiredArgsConstructor
@Slf4j
public class LearningRecordTask {
    private final StringRedisTemplate stringRedisTemplate;
    private final static String RECORD_KEY_TEMPLATE = "learning:record:{}";
    private final LearningRecordMapper learningRecordMapper;
    private final ILearningLessonService   learningLessonService;
    private final DelayQueue<DelayTask<RecordTaskData>> delayQueue = new DelayQueue<>();
    private final RedisTemplate redisTemplate;
    private volatile boolean  isRunning = true;
    @PostConstruct
    public void init(){
        CompletableFuture.runAsync(this::HandlerDelayTask);
    }
    @PreDestroy
    public void preDstroy(){
        isRunning = false;
        log.debug("关闭定时任务");
    }
    public void HandlerDelayTask() {
           while(isRunning){
               try {
                   DelayTask<RecordTaskData> take = delayQueue.take();
                   RecordTaskData data = take.getData();
                   LearningRecord learningRecord = queryData(data.getLessonId(), data.getSectionId());
                   if(learningRecord == null){
                       continue;
                   }
                   if(!data.getMoment().equals(learningRecord.getMoment())){
                       continue;
                   }
                   //更新数据库数据
                   learningRecord.setFinished(null);
                   learningRecordMapper.updateById(learningRecord);
                   LearningLesson lesson = new LearningLesson();
                   lesson.setId(data.getLessonId());
                   lesson.setLatestLearnTime(LocalDateTime.now().minusSeconds(20));
                   lesson.setLatestSectionId(data.getSectionId());
                   learningLessonService.updateById(lesson);
               } catch (InterruptedException e) {
                   log.error("任务处理异常",e);
               }
           }
    }

    public void addLearningRecord(LearningRecord learningRecord) {
        if(learningRecord == null){
            return;
        }
        //缓存Redis
        writeRecordCache(learningRecord);
        //添加延时任务
        delayQueue.add(new DelayTask<>(new RecordTaskData(learningRecord),Duration.ofSeconds(20)));
    }

    private void writeRecordCache(LearningRecord learningRecord) {
        log.debug("写入学习记录缓存");
        try {
            //缓存Redis
            String jsonStr = JsonUtils.toJsonStr(new RecordCacheData(learningRecord));
            String Key= StringUtils.format(RECORD_KEY_TEMPLATE,learningRecord.getLessonId());
            stringRedisTemplate.opsForHash().put(Key,learningRecord.getSectionId().toString(),jsonStr);
            //缓存时间
            stringRedisTemplate.expire(Key, Duration.ofMinutes(1));
        } catch (Exception e) {
            log.error("写入学习记录缓存失败",e);
        }
    }
    public LearningRecord queryData(Long lessonId,Long sectionId){
        try {
            //查询缓存
            String Key= StringUtils.format(RECORD_KEY_TEMPLATE,lessonId);
            Object o = stringRedisTemplate.opsForHash().get(Key, sectionId.toString());
            if (o == null) {
                return null;
            }
            return JsonUtils.toBean(o.toString(),LearningRecord.class);
        } catch (Exception e) {
            log.error("查询学习记录缓存失败",e);
            return null;
        }
    }
    public void deleteData(Long lessonId,Long sectionId) {
        try {
            String Key = StringUtils.format(RECORD_KEY_TEMPLATE, lessonId);
            stringRedisTemplate.opsForHash().delete(Key, sectionId.toString());
        } catch (Exception e) {
            log.error("删除学习记录缓存失败", e);
        }
    }

    @Data
    @NoArgsConstructor
    private static class RecordCacheData{
        private Long id;
        private Integer moment;
        private Boolean finished;

        public RecordCacheData(LearningRecord learningRecord) {
            this.id = learningRecord.getId();
            this.moment = learningRecord.getMoment();
            this.finished = learningRecord.getFinished();
        }
    }
    @Data
    @NoArgsConstructor
    private static class RecordTaskData{
        public RecordTaskData(LearningRecord learningRecord) {
            this.lessonId = learningRecord.getLessonId();
            this.sectionId = learningRecord.getSectionId();
            this.moment =learningRecord.getMoment();
        }
        private Long lessonId;
        private Long sectionId;
        private Integer moment;
    }
}
