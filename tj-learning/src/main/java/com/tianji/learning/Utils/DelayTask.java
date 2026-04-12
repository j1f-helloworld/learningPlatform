package com.tianji.learning.Utils;

import lombok.Data;

import java.time.Duration;
import java.util.concurrent.Delayed;
import java.util.concurrent.TimeUnit;
@Data
public class DelayTask<D> implements Delayed {
    private D data;
    private long deadLineNanos;
    public DelayTask(D data, Duration target) {
        this.data = data;
        this.deadLineNanos = System.nanoTime() + target.toNanos();
    }
    @Override
    public long getDelay(TimeUnit unit) {
        return unit.convert(Math.max(0,deadLineNanos-System.nanoTime()), TimeUnit.NANOSECONDS);
    }

    @Override
    public int compareTo(Delayed o) {
        return Long.compare(this.getDelay(TimeUnit.NANOSECONDS), o.getDelay(TimeUnit.NANOSECONDS));
    }
}
