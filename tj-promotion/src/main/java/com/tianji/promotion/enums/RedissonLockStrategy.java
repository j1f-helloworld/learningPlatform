package com.tianji.promotion.enums;

import com.tianji.promotion.utils.RedissonLock;
import org.redisson.api.RLock;

public enum RedissonLockStrategy {
    SKIP_FAST {
        @Override
        public boolean tryLock(RLock lock, RedissonLock redissonLock) throws InterruptedException {
            return lock.tryLock(0, redissonLock.leaseTime(), redissonLock.unit());
        }
    },
    FAIL_FAST {
        @Override
        public boolean tryLock(RLock lock, RedissonLock redissonLock) throws InterruptedException {
            boolean b = lock.tryLock(0, redissonLock.leaseTime(), redissonLock.unit());
            if (!b) {
                throw new RuntimeException("请求频繁");
            }
            return true;
        }
    },
    KEEP_TRYING {
        @Override
        public boolean tryLock(RLock lock, RedissonLock redissonLock) {
            lock.lock(redissonLock.leaseTime(), redissonLock.unit());
            return true;
        }
    },
    SKIP_AFTER_RETRY {
        @Override
        public boolean tryLock(RLock lock, RedissonLock redissonLock) throws InterruptedException {
            return lock.tryLock(redissonLock.waitTime(), redissonLock.leaseTime(), redissonLock.unit());
        }
    },
    FAIL_AFTER_RETRY {
        @Override
        public boolean tryLock(RLock lock, RedissonLock redissonLock) throws InterruptedException {
            boolean b = lock.tryLock(redissonLock.waitTime(), redissonLock.leaseTime(), redissonLock.unit());
            if (!b) {
                throw new RuntimeException("请求频繁");
            }
            return true;
        }
    },
    ;
    public abstract boolean tryLock(RLock lock, RedissonLock redissonLock) throws InterruptedException;
}
