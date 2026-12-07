package com.github.chainoftrustlab.bootstrap.testing;

import com.github.chainoftrustlab.bootstrap.support.Wait;
import java.time.Duration;
import org.junit.jupiter.api.extension.AfterEachCallback;
import org.junit.jupiter.api.extension.BeforeEachCallback;
import org.junit.jupiter.api.extension.ExtensionContext;

/// A time in which sleeping only moves the clock forward. Every Wait in a test that uses it ends at once, with the same
/// number of checks and the same timeouts as in real time.
///
/// Use it with `@ExtendWith(VirtualTime.class)`, or with `@RegisterExtension` to read the time that passed.
public final class VirtualTime implements Wait.Time, BeforeEachCallback, AfterEachCallback {
    private long nanos;

    @Override
    public void beforeEach(ExtensionContext context) {
        nanos = 0;
        Wait.use(this);
    }

    @Override
    public void afterEach(ExtensionContext context) {
        Wait.use(Wait.Time.SYSTEM);
    }

    @Override
    public synchronized long nanoTime() {
        return nanos;
    }

    @Override
    public synchronized void sleep(Duration duration) {
        nanos += duration.toNanos();
    }

    /// the virtual time that passed since the test started
    public synchronized Duration elapsed() {
        return Duration.ofNanos(nanos);
    }
}
