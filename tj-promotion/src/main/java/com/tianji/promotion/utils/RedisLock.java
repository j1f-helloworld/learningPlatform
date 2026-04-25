package com.tianji.promotion.utils;

import com.tianji.common.utils.BooleanUtils;
import org.springframework.data.redis.core.StringRedisTemplate;
import java.util.concurrent.TimeUnit;


public class RedisLock {
    public RedisLock(String key, StringRedisTemplate stringRedisTemplate) {
        this.key = key;
        this.stringRedisTemplate = stringRedisTemplate;
    }

    private final String  key;
    private final StringRedisTemplate stringRedisTemplate;
    public boolean getLock(long time, TimeUnit timeUnit){
        Thread thread = Thread.currentThread();
        Boolean b = stringRedisTemplate.opsForValue().setIfAbsent(key, thread.getName(), time, timeUnit);
        return BooleanUtils.isTrue(b);
    }
    public void releaseLock(){
        stringRedisTemplate.delete(key);
    }
}
