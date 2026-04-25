package com.tianji.promotion.utils;

import com.tianji.common.exceptions.BadRequestException;
import com.tianji.promotion.enums.RedissonLockType;
import lombok.RequiredArgsConstructor;
import org.redisson.api.RLock;
import org.redisson.api.RedissonClient;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class RedissonLockFactory {
    private final RedissonClient redissonClient;
    public RLock getLock(String name, RedissonLockType type) {
        switch (type) {
            case REENTRY_LOCK:
                return redissonClient.getLock(name);
            case FAIR_LOCK:
                return redissonClient.getFairLock(name);
            case READ_LOCK:
                return redissonClient.getReadWriteLock(name).readLock();
            case WRITE_LOCK:
                return redissonClient.getReadWriteLock(name).writeLock();
            default:
                throw new BadRequestException("不支持的锁类型");
        }
    }
}
