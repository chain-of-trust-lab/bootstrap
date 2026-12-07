package com.github.chainoftrustlab.bootstrap.support;

import java.time.Duration;
import java.util.function.BooleanSupplier;

/// How long to wait for something, and how often to check it.
public record Wait(int timeoutSeconds, int intervalSeconds) {
    /// the ledger and the agents after a rebuild
    public static final Wait STARTUP = new Wait(900, 10);

    /// a connection, a credential exchange or a role registration
    public static final Wait EXCHANGE = new Wait(180, 3);

    /// the time the other agent gets to show an existing connection before it is stale
    public static final Wait STALE = new Wait(15, 3);

    /// where waiting gets the time from. Tests replace it with a virtual time, so that no test sleeps
    public interface Time {
        Time SYSTEM = new Time() {
            @Override
            public long nanoTime() {
                return System.nanoTime();
            }

            @Override
            public void sleep(Duration duration) throws InterruptedException {
                Thread.sleep(duration);
            }
        };

        long nanoTime();

        void sleep(Duration duration) throws InterruptedException;
    }

    private static volatile Time time = Time.SYSTEM;

    /// for tests only: every wait uses this time until it is replaced again
    public static void use(Time replacement) {
        time = replacement;
    }

    /// waits until done, and fails after the timeout
    public void require(String what, BooleanSupplier done) {
        if (!until(what, done)) throw Fail.ofTimeout(timeoutSeconds, what);
    }

    /// waits until done: false if it is not done within the timeout
    public boolean until(String what, BooleanSupplier done) {
        var deadline = time.nanoTime() + Duration.ofSeconds(timeoutSeconds).toNanos();

        while (!done.getAsBoolean()) {
            if (time.nanoTime() > deadline) return false;
            System.out.printf("  waiting for %s...%n", what);

            try {
                time.sleep(Duration.ofSeconds(intervalSeconds));
            } catch (InterruptedException _) {
                Thread.currentThread().interrupt();
                throw Fail.ofInterrupted();
            }
        }

        return true;
    }
}
