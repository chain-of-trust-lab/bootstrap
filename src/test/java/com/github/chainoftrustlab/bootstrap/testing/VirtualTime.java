package com.github.chainoftrustlab.bootstrap.testing;

import com.github.chainoftrustlab.bootstrap.support.Wait;
import java.time.Duration;

public final class VirtualTime implements Wait.Time {
    private long nanos;

    @Override
    public synchronized long nanoTime() {
        return nanos;
    }

    @Override
    public synchronized void sleep(Duration duration) {
        nanos += duration.toNanos();
    }

    public synchronized Duration elapsed() {
        return Duration.ofNanos(nanos);
    }
}
